package com.inglesnatela.app.dados

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.inglesnatela.app.nucleo.texto.chave
import com.inglesnatela.app.nucleo.treino.Salvo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

/** [dia] é o número do dia no calendário (dias desde 1970). */
@Serializable
data class DiaDeTreino(val dia: Long, val feitos: Int, val acertos: Int)

fun diaDe(momento: Long): Long = Instant.ofEpochMilli(momento).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

/** As palavras e frases salvas e o histórico de treino. Só existe no aparelho. */
class Banco(contexto: Context, private val agora: () -> Long = System::currentTimeMillis) : SQLiteOpenHelper(contexto, "treino.db", null, 1) {
    private val estado = MutableStateFlow(lerSalvos(readableDatabase))

    /** Tudo o que foi salvo, do mais antigo para o mais novo. */
    val salvos: StateFlow<List<Salvo>> = estado.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE salvos (id TEXT PRIMARY KEY, chave TEXT NOT NULL UNIQUE, en TEXT NOT NULL, pt TEXT NOT NULL, origem TEXT NOT NULL, frase TEXT, criadoEm INTEGER NOT NULL, " +
                "ef REAL NOT NULL, intervalo INTEGER NOT NULL, repeticoes INTEGER NOT NULL, proximo INTEGER NOT NULL, mudadoEm INTEGER NOT NULL)",
        )
        db.execSQL("CREATE TABLE dias (dia INTEGER PRIMARY KEY, feitos INTEGER NOT NULL, acertos INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE conhecidas (en TEXT PRIMARY KEY)")
    }

    override fun onUpgrade(db: SQLiteDatabase, antiga: Int, nova: Int) = Unit

    /** Guarda uma palavra ou frase. Se ela já estava salva com a mesma tradução, devolve a que já existia. */
    @Synchronized
    fun salvar(en: String, pt: String, origem: String, frase: String? = null): Salvo =
        achar(en, pt) ?: Salvo(UUID.randomUUID().toString(), en.trim(), pt.trim(), origem, agora(), frase?.trim()?.takeIf { it.isNotEmpty() && it != en.trim() }).also(::gravar)

    fun achar(en: String, pt: String): Salvo? = chaveDe(en, pt).let { c -> salvos.value.firstOrNull { chaveDe(it.en, it.pt) == c } }

    @Synchronized
    fun tirar(id: String) {
        writableDatabase.delete("salvos", "id = ?", arrayOf(id))
        estado.value = estado.value.filter { it.id != id }
    }

    /** Grava uma palavra já com a agenda dela: uma nova do treino, ou uma que a pessoa quis de volta depois de [tirar]. */
    fun guardar(s: Salvo) = gravar(s)

    /** O que é para rever hoje, a qualquer hora: quem treinou ontem à noite pode treinar hoje cedo. */
    fun devidos(): List<Salvo> = diaDe(agora()).let { hoje -> salvos.value.filter { diaDe(it.proximo) <= hoje } }

    /** Guarda a nova data de uma palavra treinada e soma no dia de hoje. */
    @Synchronized
    fun treinado(s: Salvo, acertou: Boolean) {
        gravar(s)
        val hoje = diaDe(agora())
        val antes = treinosPorDia().firstOrNull { it.dia == hoje } ?: DiaDeTreino(hoje, 0, 0)
        gravarDia(DiaDeTreino(hoje, antes.feitos + 1, antes.acertos + if (acertou) 1 else 0))
    }

    fun treinosPorDia(): List<DiaDeTreino> = readableDatabase.ler("SELECT dia, feitos, acertos FROM dias ORDER BY dia") { DiaDeTreino(it.getLong(0), it.getInt(1), it.getInt(2)) }

    /** Marca uma palavra que não precisa aparecer entre as novas. */
    fun jaSei(en: String) {
        writableDatabase.insertWithOnConflict("conhecidas", null, ContentValues().apply { put("en", chave(en)) }, SQLiteDatabase.CONFLICT_IGNORE)
    }

    fun conhecidas(): Set<String> = readableDatabase.ler("SELECT en FROM conhecidas") { it.getString(0) }.toSet()

    /** Junta uma cópia de segurança ao que já existe; vale sempre o treino mais recente. Devolve quantas palavras eram novas. */
    @Synchronized
    internal fun juntar(outros: List<Salvo>, dias: List<DiaDeTreino>, conhecidas: List<String>): Int {
        val db = writableDatabase
        var novas = 0
        db.beginTransaction()
        try {
            for (s in outros) {
                val meu = achar(s.en, s.pt)
                if (meu == null) novas++
                if (meu == null || s.mudadoEm > meu.mudadoEm) gravar(if (meu == null) s else s.copy(id = meu.id))
            }
            val meus = treinosPorDia().associateBy { it.dia }
            for (d in dias) if (d.feitos > (meus[d.dia]?.feitos ?: 0)) gravarDia(d)
            conhecidas.forEach(::jaSei)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
            estado.value = lerSalvos(db)
        }
        return novas
    }

    @Synchronized
    private fun gravar(s: Salvo) {
        val valores = ContentValues().apply {
            put("id", s.id); put("chave", chaveDe(s.en, s.pt)); put("en", s.en); put("pt", s.pt); put("origem", s.origem); put("frase", s.frase); put("criadoEm", s.criadoEm)
            put("ef", s.ef); put("intervalo", s.intervalo); put("repeticoes", s.repeticoes); put("proximo", s.proximo); put("mudadoEm", s.mudadoEm)
        }
        // Atualizar em vez de trocar a linha mantém a ordem em que as palavras foram salvas.
        if (writableDatabase.update("salvos", valores, "id = ?", arrayOf(s.id)) == 0) writableDatabase.insertWithOnConflict("salvos", null, valores, SQLiteDatabase.CONFLICT_REPLACE)
        val lista = estado.value
        val lugar = lista.indexOfFirst { it.id == s.id }
        estado.value = if (lugar >= 0) lista.toMutableList().also { it[lugar] = s } else (lista + s).sortedBy { it.criadoEm }
    }

    private fun lerSalvos(db: SQLiteDatabase): List<Salvo> = db.ler("SELECT * FROM salvos ORDER BY criadoEm, rowid") { it.salvo() }

    private fun gravarDia(d: DiaDeTreino) {
        val valores = ContentValues().apply { put("dia", d.dia); put("feitos", d.feitos); put("acertos", d.acertos) }
        writableDatabase.insertWithOnConflict("dias", null, valores, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun chaveDe(en: String, pt: String) = chave(en) + "\t" + chave(pt)

    private fun <T> SQLiteDatabase.ler(consulta: String, linha: (Cursor) -> T): List<T> = rawQuery(consulta, null).use { c -> buildList { while (c.moveToNext()) add(linha(c)) } }

    private fun Cursor.salvo(): Salvo {
        fun texto(coluna: String) = getString(getColumnIndexOrThrow(coluna))
        fun longo(coluna: String) = getLong(getColumnIndexOrThrow(coluna))
        return Salvo(
            texto("id"), texto("en"), texto("pt"), texto("origem"), longo("criadoEm"), texto("frase"),
            getDouble(getColumnIndexOrThrow("ef")), longo("intervalo").toInt(), longo("repeticoes").toInt(), longo("proximo"), longo("mudadoEm"),
        )
    }
}
