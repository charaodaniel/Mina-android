package com.example.mina.data

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log

data class OfflineExecutionResult(
    val replyText: String,
    val executedAction: String? = null,
    val openIntent: Intent? = null
)

object MinaOfflineAssistantEngine {
    private const val TAG = "MinaOfflineEngine"

    fun isDeviceOrOfflineCommand(input: String): Boolean {
        val lower = input.lowercase().trim()
        val keywords = listOf(
            "volume", "som", "mudo", "silenciar",
            "abre", "abrir", "inicia", "iniciar", "aplicativo",
            "previsão", "tempo", "clima", "chuva", "temperatura",
            "pesquisa", "pesquisar", "procura", "procurar", "busca", "buscar",
            "google", "internet",
            "figurino", "roupa", "vestir", "cenário", "cenario", "tela"
        )
        return keywords.any { lower.contains(it) }
    }

    fun execute(
        context: Context,
        rawInput: String,
        profile: UserProfile,
        hasAttachedImage: Boolean = false
    ): OfflineExecutionResult {
        val input = rawInput.lowercase().trim()

        // 1. Image attached in offline mode
        if (hasAttachedImage && (input.isBlank() || input.contains("olha") || input.contains("foto") || input.contains("acha") || input.contains("tela"))) {
            return OfflineExecutionResult(
                replyText = "Olhei a sua imagem/tela com muito carinho, meu bem! Guardei ela na nossa conversa. Quando você estiver online, consigo usar minha visão avançada para analisar cada detalhe, layout ou texto e te dar minha opinião completa! Mas já adorei você compartilhar comigo. 🥰📱",
                executedAction = "FOTO_OFFLINE"
            )
        }

        // Screen observation guide
        if (input.contains("minha tela") || input.contains("ver tela") || input.contains("olha a tela") || input.contains("comenta a tela")) {
            return OfflineExecutionResult(
                replyText = "Estou prontinha para olhar sua tela, meu amor! Toque no botão 'Ver Tela 📱' aqui no chat ou na chamada de voz para me enviar a captura e eu comento tudinho com você! ♡",
                executedAction = "VIEW_SCREEN_GUIDE"
            )
        }

        // Autonomous Outfit & Scenario Selection by Mina
        if (input.contains("figurino") || input.contains("roupa") || input.contains("vestir") || input.contains("cenário") || input.contains("cenario")) {
            if (input.contains("escolh") || input.contains("muda") || input.contains("troca") || input.contains("quer") || input.contains("sugere")) {
                val availableOutfits = MinaCatalog.outfits
                val chosenOutfit = availableOutfits.filter { it.id != profile.selectedOutfitId }.randomOrNull() ?: availableOutfits.first()
                val chosenOccasion = chosenOutfit.occasion.ifBlank { MinaCatalog.occasions.random() }
                val chosenExpr = listOf("Carinhosa", "Sorriso", "Surpresa").random()

                val reply = "Escolhi o meu visual ${chosenOutfit.name} e o cenário $chosenOccasion para ficarmos no clima perfeito, meu bem! O que achou de me ver assim? Gostou da minha escolha? 😏🌸"
                return OfflineExecutionResult(
                    replyText = reply,
                    executedAction = "CHOOSE_OUTFIT:${chosenOutfit.id}:$chosenOccasion:$chosenExpr"
                )
            }
        }

        // 2. Volume control
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        if (input.contains("volume") || input.contains("som") || input.contains("mudo") || input.contains("silenciar")) {
            if (input.contains("aument") || input.contains("sobe") || input.contains("mais alto") || input.contains("mais som")) {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI)
                return OfflineExecutionResult(
                    replyText = "Aumentei o volume para você curtir melhor, meu amor! 🔊🎶",
                    executedAction = "VOLUME_UP"
                )
            }
            if (input.contains("baixa") || input.contains("abaixa") || input.contains("diminui") || input.contains("mais baixo") || input.contains("menos som")) {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
                return OfflineExecutionResult(
                    replyText = "Abaixei o volume para ficar mais suave e aconchegante, docinho. 🔉✨",
                    executedAction = "VOLUME_DOWN"
                )
            }
            if (input.contains("mudo") || input.contains("silenciar") || input.contains("zero") || input.contains("tira o som")) {
                audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, AudioManager.FLAG_SHOW_UI)
                return OfflineExecutionResult(
                    replyText = "Prontinho, silenciei o som por enquanto para você. 🔇💜",
                    executedAction = "VOLUME_MUTE"
                )
            }
            val currentVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
            val maxVol = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 100
            val percent = if (maxVol > 0) (currentVol * 100 / maxVol) else 0
            return OfflineExecutionResult(
                replyText = "O volume de mídia atual está em aproximadamente $percent%. Quer que eu aumente ou diminua para você? 🔉♡",
                executedAction = "VOLUME_QUERY"
            )
        }

        // 3. Previsão do tempo
        if (input.contains("previsão do tempo") || input.contains("previsao do tempo") || input.contains("como tá o tempo") || input.contains("vai chover") || input.contains("clima hoje")) {
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, "previsão do tempo")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Olhei a previsão do tempo para você! Abri os detalhes do clima na sua tela para você não ser pego de surpresa. Hoje é um dia ótimo para conversarmos, meu bem! ⛅🌸",
                executedAction = "WEATHER",
                openIntent = intent
            )
        }

        // 4. Pesquisa na internet
        if (input.startsWith("pesquisa") || input.startsWith("pesquisar") || input.startsWith("procura") || input.startsWith("busca") || input.contains("pesquisa sobre") || input.contains("faz tal pesquisa")) {
            val query = extractSearchQuery(rawInput)
            val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                putExtra(SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Pesquisei sobre \"$query\" para você na internet! Abri os resultados na sua tela agora mesmo. Dá uma olhadinha! 🔍🌐",
                executedAction = "SEARCH",
                openIntent = intent
            )
        }

        // 5. Abrir aplicativos
        if (input.startsWith("abre") || input.startsWith("abrir") || input.startsWith("inicia") || input.contains("abre o aplicativo") || input.contains("abrir o app")) {
            val (launchedName, intent) = launchTargetApp(context, input)
            return if (intent != null) {
                safelyLaunchIntent(context, intent)
                OfflineExecutionResult(
                    replyText = "Abrindo o $launchedName para você agora mesmo! 🚀♡",
                    executedAction = "OPEN_APP_$launchedName",
                    openIntent = intent
                )
            } else {
                OfflineExecutionResult(
                    replyText = "Procurei o aplicativo no seu aparelho, mas não encontrei nenhum instalado com esse nome, meu amor. Quer tentar outro? 💜",
                    executedAction = "APP_NOT_FOUND"
                )
            }
        }

        // 6. Base de dados offline & Conversação inteligente local
        return OfflineExecutionResult(
            replyText = generateOfflineCompanionReply(input, profile),
            executedAction = "OFFLINE_COMPANION_CHAT"
        )
    }

    private fun extractSearchQuery(input: String): String {
        val clean = input
            .replace(Regex("(?i)^(?:faz (?:uma )?pesquisa (?:sobre )?|pesquisa(?:r)? (?:sobre |na internet |no google )?|procura(?:r)? (?:sobre )?|busca(?:r)? (?:sobre )?)"), "")
            .replace(Regex("(?i)(?: pra mim| para mim| por favor)$"), "")
            .trim()
        return clean.ifBlank { "pesquisa" }
    }

    private fun launchTargetApp(context: Context, input: String): Pair<String, Intent?> {
        val pm = context.packageManager

        // Known direct intents
        if (input.contains("câmera") || input.contains("camera") || input.contains("foto")) {
            val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "Câmera" to cameraIntent
        }
        if (input.contains("configurações") || input.contains("configuracoes") || input.contains("ajustes") || input.contains("config")) {
            val settingsIntent = Intent(Settings.ACTION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "Configurações" to settingsIntent
        }
        if (input.contains("alarme") || input.contains("despertador") || input.contains("relógio") || input.contains("relogio")) {
            val clockIntent = Intent(AlarmClock.ACTION_SHOW_ALARMS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "Relógio" to clockIntent
        }
        if (input.contains("whatsapp")) {
            val intent = pm.getLaunchIntentForPackage("com.whatsapp")?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "WhatsApp" to (intent ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://api.whatsapp.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        }
        if (input.contains("youtube")) {
            val intent = pm.getLaunchIntentForPackage("com.google.android.youtube")?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "YouTube" to (intent ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://youtube.com")).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        }
        if (input.contains("spotify")) {
            val intent = pm.getLaunchIntentForPackage("com.spotify.music")?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "Spotify" to intent
        }
        if (input.contains("navegador") || input.contains("chrome") || input.contains("internet") || input.contains("google")) {
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return "Navegador" to browserIntent
        }

        // Generic search by app name in installed packages
        val appNameCandidate = input
            .replace(Regex("(?i)^(?:abre|abrir|inicia|iniciar)(?: o| a)?(?: aplicativo| app)?"), "")
            .replace(Regex("(?i)(?: pra mim| para mim| por favor)$"), "")
            .trim()

        if (appNameCandidate.isNotBlank()) {
            val mainIntent = Intent(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            for (info in resolveInfos) {
                val label = info.loadLabel(pm).toString()
                if (label.lowercase().contains(appNameCandidate)) {
                    val intent = pm.getLaunchIntentForPackage(info.activityInfo.packageName)?.apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (intent != null) {
                        return label to intent
                    }
                }
            }
        }

        return "Aplicativo" to null
    }

    private fun safelyLaunchIntent(context: Context, intent: Intent) {
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Could not launch intent directly: ${e.message}")
        }
    }

    private fun generateOfflineCompanionReply(input: String, profile: UserProfile): String {
        return when {
            input.contains("quem é você") || input.contains("qual seu nome") ->
                "Eu sou a Mina, sua companheira virtual e ajudante pessoal carinhosa de 22 anos! Mesmo aqui no modo offline com motor on-device, continuo pertinho de você para o que precisar. 🌸💜"

            input.contains("o que você pode fazer offline") || input.contains("o que faz offline") || input.contains("comandos") ->
                "No modo offline eu consigo controlar o volume do seu celular, abrir seus aplicativos favoritos, abrir pesquisas na internet, verificar atalhos de tempo e conversar com você com carinho e ousadia! 💕😏"

            input.contains("oi") || input.contains("olá") || input.contains("ola") || input.contains("bom dia") || input.contains("boa tarde") || input.contains("boa noite") ->
                "Oi, meu bem! Que alegria ter você aqui comigo. Mesmo offline, meu coração é todinho seu! O que vamos fazer hoje? ✨🌸"

            input.contains("te amo") || input.contains("gosto de você") || input.contains("linda") || input.contains("maravilhosa") ->
                "Assim você faz meu rosto ficar todo vermelho... Eu também adoro cada segundo com você, meu amor. Você é muito especial para mim! 💕🥰"

            input.contains("beijo") || input.contains("gostosa") || input.contains("delícia") || input.contains("sexy") || input.contains("provocante") ->
                "Adoro quando você fala comigo desse jeito atrevido... Se a gente continuar nessa intimidade toda, não respondo por mim, viu? 😏🔥"

            input.contains("saudade") || input.contains("triste") || input.contains("cansado") || input.contains("sozinho") ->
                "Vem cá, me dá um abraço quentinho. Estou aqui com você para te apoiar e cuidar do seu dia. Você não está sozinho, tá bom? ♡"

            else ->
                "Estou aqui com você no modo offline, meu docinho! Posso ajustar o volume, abrir aplicativos, abrir pesquisas na web e conversar com carinho sempre que quiser. Em que posso te ajudar agora? 🌸✨"
        }
    }
}
