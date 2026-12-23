#!/usr/bin/env bash
# Compila o motor de tradução. Uso: ./compilar.sh [arm64-v8a] [x86_64] [linux]
#   arm64-v8a  celulares        x86_64  emulador        linux  testes no computador
# Precisa de cmake, ninja, git e, para Android, de ANDROID_NDK.
set -euo pipefail
aqui="$(cd "$(dirname "$0")" && pwd)"
obras="${OBRAS:-$aqui/obras}"
fonte="${BERGAMOT:-$obras/bergamot-translator}"
revisao=9271618ebbdc5d21ac4dc4df9e72beb7ce644774
[ $# -gt 0 ] || set -- arm64-v8a

if [ ! -d "$fonte" ]; then
  git clone https://github.com/browsermt/bergamot-translator "$fonte"
  git -C "$fonte" checkout -q "$revisao"
  git -C "$fonte" submodule update --init 3rd_party/marian-dev 3rd_party/ssplit-cpp
  m="$fonte/3rd_party/marian-dev"
  git -C "$m" submodule update --init src/3rd_party/{sentencepiece,ruy,simd_utils,intgemm}
  git -C "$m/src/3rd_party/ruy" submodule update --init third_party/cpuinfo
  git -C "$m" apply "$aqui/ajustes-marian.patch"
fi

comum=(-G Ninja -DCMAKE_BUILD_TYPE=Release -DBERGAMOT="$fonte" -DCMAKE_POLICY_VERSION_MINIMUM=3.5
  -DCOMPILE_CUDA=off -DCOMPILE_CPU=on -DUSE_MKL=off -DUSE_RUY=ON -DUSE_RUY_SGEMM=ON -DUSE_DOXYGEN=OFF
  -DGIT_SUBMODULE=OFF -DSSPLIT_USE_INTERNAL_PCRE2=ON -DTHREADS_PREFER_PTHREAD_FLAG=ON -Wno-dev)
android=(-DCMAKE_TOOLCHAIN_FILE="${ANDROID_NDK:-}/build/cmake/android.toolchain.cmake" -DANDROID_PLATFORM=android-28
  -DANDROID_STL=c++_static -DCMAKE_HAVE_THREADS_LIBRARY=1 -DCMAKE_USE_WIN32_THREADS_INIT=0 -DCMAKE_USE_PTHREADS_INIT=1)

for alvo in "$@"; do
  case "$alvo" in
    arm64-v8a) extra=("${android[@]}" -DANDROID_ABI=arm64-v8a -DBUILD_ARCH=armv8-a) ; destino="$aqui/../app/src/main/jniLibs/arm64-v8a" ;;
    x86_64)    extra=("${android[@]}" -DANDROID_ABI=x86_64 -DBUILD_ARCH=x86-64-v2) ; destino="$aqui/../app/src/debug/jniLibs/x86_64" ;;
    linux)     extra=(-DBUILD_ARCH=x86-64-v3) ; destino="$aqui/../app/src/test/nativo" ;;
    *) echo "alvo desconhecido: $alvo" >&2; exit 2 ;;
  esac
  cmake -S "$aqui" -B "$obras/$alvo" "${comum[@]}" "${extra[@]}"
  cmake --build "$obras/$alvo" --target ingles
  mkdir -p "$destino" && cp "$obras/$alvo/libingles.so" "$destino/"
  ls -la "$destino/libingles.so"
done
