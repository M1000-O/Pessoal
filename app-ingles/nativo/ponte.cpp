// Ponte entre o app e o motor de tradução do Firefox (bergamot-translator).
//
// Um "motor" guarda até dois modelos (inglês → português e o contrário), cada um
// com uma cópia de trabalho por fio de execução. O texto entra e sai em UTF-8 por
// byte[][], porque as strings do JNI não aceitam emoji.

#include <jni.h>

#include <algorithm>
#include <atomic>
#include <cstring>
#include <exception>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <thread>
#include <vector>

#include "common/logging.h"
#include "translator/batch.h"
#include "translator/logging.h"
#include "translator/parser.h"
#include "translator/request.h"
#include "translator/response.h"
#include "translator/translation_model.h"

namespace {

using namespace marian::bergamot;

// Mesmos ajustes que o Firefox usa com estes modelos. O limite de tamanho é 3 vezes
// o original porque texto de botão cresce muito em português.
// As frases já chegam separadas pelo app, que conhece "Mr." e "St.".
// "vocabs" só dá nome ao vocabulário, que vem da memória; sem ele o motor cai.
//
// O Firefox também usa uma lista de palavras candidatas para ganhar tempo. Aqui ela
// fica de fora: em conversa ela esconde a palavra certa e o motor inventa outra
// ("Não apandei o teu nome"), e a escolha mudava conforme as frases vizinhas do lote.
constexpr const char *AJUSTES = R"(
beam-size: 1
normalize: 1.0
word-penalty: 0
cpu-threads: 0
gemm-precision: int8shiftAlphaAll
skip-cost: true
quiet: true
quiet-translation: true
max-length-break: 128
mini-batch-words: 384
workspace: 32
max-length-factor: 3.0
ssplit-mode: sentence
vocabs: [vocabulario.spm, vocabulario.spm]
)";

constexpr size_t PEDACOS_POR_LOTE = 256;

struct Motor {
  explicit Motor(size_t f) : registro(marian::bergamot::Logger::Config{}), fios(f) {}

  marian::bergamot::Logger registro;  // precisa existir antes de qualquer modelo
  std::shared_ptr<TranslationModel> modelos[2];
  const size_t fios;
  size_t pedidos = 0;
  std::mutex trava;
};

std::vector<std::string> traduzir(Motor &motor, int sentido, std::vector<std::string> &&textos) {
  std::lock_guard<std::mutex> guarda(motor.trava);
  auto &modelo = motor.modelos[sentido];
  if (!modelo) throw std::runtime_error("modelo não carregado");

  std::vector<Response> respostas(textos.size());
  std::optional<TranslationCache> semMemoria;
  std::vector<RequestSentence> frases;
  for (size_t i = 0; i < textos.size(); ++i) {
    auto aoTerminar = [i, &respostas](Response &&r) { respostas[i] = std::move(r); };
    auto pedido = modelo->makeRequest(motor.pedidos++, std::move(textos[i]), aoTerminar, ResponseOptions{}, semMemoria);
    for (size_t frase = 0; frase < pedido->numSegments(); ++frase) frases.emplace_back(frase, pedido);
  }

  // Frases de tamanho parecido vão juntas: é duas vezes mais rápido do que uma por uma.
  std::stable_sort(frases.begin(), frases.end(),
                   [](const auto &a, const auto &b) { return a.numTokens() < b.numTokens(); });
  std::vector<Batch> lotes;
  for (const auto &frase : frases) {
    if (lotes.empty() || (lotes.back().size() + 1) * frase.numTokens() > PEDACOS_POR_LOTE) lotes.emplace_back();
    lotes.back().add(frase);
  }

  std::atomic<size_t> proximo{0};
  std::exception_ptr erro;
  std::mutex travaDoErro;
  auto trabalhar = [&](size_t fio) {
    try {
      for (size_t k; (k = proximo++) < lotes.size();) modelo->translateBatch(fio, lotes[k]);
    } catch (...) {
      std::lock_guard<std::mutex> g(travaDoErro);
      if (!erro) erro = std::current_exception();
      proximo = lotes.size();
    }
  };

  const size_t usados = std::min(motor.fios, lotes.size());
  std::vector<std::thread> ajudantes;
  for (size_t f = 1; f < usados; ++f) ajudantes.emplace_back(trabalhar, f);
  if (usados > 0) trabalhar(0);
  for (auto &ajudante : ajudantes) ajudante.join();
  if (erro) std::rethrow_exception(erro);

  std::vector<std::string> saida;
  saida.reserve(respostas.size());
  for (auto &r : respostas) saida.push_back(std::move(r.target.text));
  return saida;
}

AlignedMemory copiar(JNIEnv *env, jobject dados, size_t alinhamento) {
  const void *origem = env->GetDirectBufferAddress(dados);
  const jlong tamanho = env->GetDirectBufferCapacity(dados);
  if (!origem || tamanho <= 0) throw std::runtime_error("arquivo do modelo vazio ou ilegível");
  AlignedMemory memoria(static_cast<size_t>(tamanho), alinhamento);
  std::memcpy(memoria.begin(), origem, static_cast<size_t>(tamanho));
  return memoria;
}

// Executa e transforma qualquer erro do motor em exceção do lado de lá.
template <class Acao>
auto protegido(JNIEnv *env, Acao acao) -> decltype(acao()) {
  try {
    return acao();
  } catch (const std::exception &e) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
  } catch (...) {
    env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), "erro desconhecido no motor de tradução");
  }
  return decltype(acao())();
}

}  // namespace

#define PONTE(nome) JNIEXPORT JNICALL Java_com_inglesnatela_app_motor_PonteNativa_##nome

extern "C" {

jlong PONTE(criar)(JNIEnv *env, jobject, jint fios) {
  return protegido(env, [&]() -> jlong {
    marian::setThrowExceptionOnAbort(true);
    return reinterpret_cast<jlong>(new Motor(static_cast<size_t>(std::max(1, static_cast<int>(fios)))));
  });
}

void PONTE(carregar)(JNIEnv *env, jobject, jlong motor, jint sentido, jobject modelo, jobject vocabulario) {
  protegido(env, [&]() -> void {
    auto &m = *reinterpret_cast<Motor *>(motor);
    MemoryBundle memoria;
    memoria.models.push_back(copiar(env, modelo, 256));
    auto vocab = std::make_shared<AlignedMemory>(copiar(env, vocabulario, 64));
    memoria.vocabs = {vocab, vocab};
    std::lock_guard<std::mutex> guarda(m.trava);
    m.modelos[sentido] = std::make_shared<TranslationModel>(AJUSTES, std::move(memoria), m.fios);
  });
}

jobjectArray PONTE(traduzir)(JNIEnv *env, jobject, jlong motor, jint sentido, jobjectArray textos) {
  return protegido(env, [&]() -> jobjectArray {
    const jsize quantos = env->GetArrayLength(textos);
    std::vector<std::string> entrada(static_cast<size_t>(quantos));
    for (jsize i = 0; i < quantos; ++i) {
      auto bytes = static_cast<jbyteArray>(env->GetObjectArrayElement(textos, i));
      const jsize n = env->GetArrayLength(bytes);
      entrada[i].resize(static_cast<size_t>(n));
      env->GetByteArrayRegion(bytes, 0, n, reinterpret_cast<jbyte *>(&entrada[i][0]));
      env->DeleteLocalRef(bytes);
    }
    const auto saida = traduzir(*reinterpret_cast<Motor *>(motor), sentido, std::move(entrada));
    jobjectArray resultado = env->NewObjectArray(quantos, env->FindClass("[B"), nullptr);
    for (jsize i = 0; i < quantos && resultado; ++i) {
      const auto &texto = saida[static_cast<size_t>(i)];
      jbyteArray bytes = env->NewByteArray(static_cast<jsize>(texto.size()));
      if (!bytes) return nullptr;
      env->SetByteArrayRegion(bytes, 0, static_cast<jsize>(texto.size()),
                              reinterpret_cast<const jbyte *>(texto.data()));
      env->SetObjectArrayElement(resultado, i, bytes);
      env->DeleteLocalRef(bytes);
    }
    return resultado;
  });
}

void PONTE(liberar)(JNIEnv *, jobject, jlong motor) { delete reinterpret_cast<Motor *>(motor); }

}  // extern "C"
