package com.example.data.repository

import com.example.data.local.RecordedVideoEntity
import com.example.data.local.ScriptDao
import com.example.data.local.TeleprompterScriptEntity
import com.example.data.local.VideoDao
import com.example.data.preferences.StudioPreferences
import com.example.data.preferences.StudioSettings
import kotlinx.coroutines.flow.Flow

class StudioRepository(
    private val scriptDao: ScriptDao,
    private val videoDao: VideoDao,
    private val preferences: StudioPreferences
) {
    val scriptsFlow: Flow<List<TeleprompterScriptEntity>> = scriptDao.observeAllScripts()
    val videosFlow: Flow<List<RecordedVideoEntity>> = videoDao.observeAllVideos()
    val settingsFlow: Flow<StudioSettings> = preferences.settingsFlow

    fun observeVideo(id: Long): Flow<RecordedVideoEntity?> = videoDao.observeVideoById(id)

    suspend fun ensureStarterScriptsSeeded(): Long? {
        if (scriptDao.countScripts() > 0) return null
        val now = System.currentTimeMillis()
        val starters = listOf(
            TeleprompterScriptEntity(
                title = "Boas-vindas ao FocoScript",
                content = "Olá! Seja muito bem-vindo ao FocoScript.\n\n" +
                    "Arraste esta janela livremente para perto da lente da sua câmera e grave olhando direto para o público.\n\n" +
                    "Você pode ajustar a velocidade de leitura, o tamanho da letra, a cor de fundo e a transparência enquanto prepara sua tomada.\n\n" +
                    "Quando terminar de gravar, revise tudo na pré-visualização e escolha se deseja salvar na galeria ou tentar de novo.\n\n" +
                    "Pronto para gravar? Vamos começar!",
                createdAt = now,
                updatedAt = now
            ),
            TeleprompterScriptEntity(
                title = "Abertura para Reels / Shorts",
                content = "Você sabia que a maioria das pessoas abandona um vídeo nos primeiros três segundos?\n\n" +
                    "Aqui vão três dicas rápidas para prender a atenção logo de cara:\n\n" +
                    "Primeiro: comece direto na promessa ou em uma pergunta curiosa.\n\n" +
                    "Segundo: fale com energia natural olhando diretamente para a câmera.\n\n" +
                    "Terceiro: faça cortes limpos e termine com uma chamada clara para ação.\n\n" +
                    "Salve este vídeo para aplicar na sua próxima gravação!",
                createdAt = now - 60_000,
                updatedAt = now - 60_000
            ),
            TeleprompterScriptEntity(
                title = "Apresentação Horizontal (YouTube)",
                content = "Fala, pessoal! No vídeo de hoje eu vou mostrar o passo a passo completo para você gravar conteúdos com aparência profissional usando apenas o seu celular.\n\n" +
                    "Se você ainda não é inscrito, aproveite para se inscrever agora e ativar as notificações.\n\n" +
                    "Primeiro, posicione a câmera na altura dos olhos e escolha uma iluminação suave de frente para o rosto.\n\n" +
                    "Depois, conecte seu microfone externo ou de lapela para garantir um áudio limpo e sem eco.\n\n" +
                    "Por fim, ajuste o teleprompter no topo da tela e fale com calma. Vamos para o conteúdo!",
                createdAt = now - 120_000,
                updatedAt = now - 120_000
            )
        )
        val firstId = scriptDao.insertScript(starters.first())
        scriptDao.insertAll(starters.drop(1))
        preferences.update { it.copy(activeScriptId = firstId) }
        return firstId
    }

    suspend fun saveScript(id: Long?, title: String, content: String): Long {
        val now = System.currentTimeMillis()
        return if (id == null || id <= 0L) {
            scriptDao.insertScript(
                TeleprompterScriptEntity(
                    title = title.trim().ifBlank { "Roteiro sem título" },
                    content = content.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = scriptDao.getScriptById(id)
            val entity = TeleprompterScriptEntity(
                id = id,
                title = title.trim().ifBlank { "Roteiro sem título" },
                content = content.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
            scriptDao.updateScript(entity)
            id
        }
    }

    suspend fun duplicateScript(script: TeleprompterScriptEntity): Long {
        val now = System.currentTimeMillis()
        return scriptDao.insertScript(
            script.copy(
                id = 0L,
                title = "${script.title} (Cópia)",
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteScript(id: Long) {
        scriptDao.deleteScriptById(id)
    }

    suspend fun saveVideoRecord(video: RecordedVideoEntity): Long {
        return videoDao.insertVideo(video)
    }

    suspend fun updateVideoRecord(video: RecordedVideoEntity) {
        videoDao.updateVideo(video)
    }

    suspend fun deleteVideoRecord(id: Long) {
        videoDao.deleteVideoById(id)
    }

    suspend fun getVideoById(id: Long): RecordedVideoEntity? = videoDao.getVideoById(id)

    suspend fun updateSettings(transform: (StudioSettings) -> StudioSettings) {
        preferences.update(transform)
    }
}
