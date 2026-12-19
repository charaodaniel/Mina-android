package com.example.mina.data

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log

enum class VoiceSettingTarget {
    VOICE,
    WAKE_WORD,
    HANDS_FREE,
    NOTIFICATIONS,
    ANIMATIONS,
    THEME_DARK,
    THEME_LIGHT,
    THEME_AUTO,
    ECONOMIC_MODE,
    THINKING_DEEP,
    THINKING_FAST,
    FAILOVER,
    OFFLINE_MODE,
    MORE_AFFECTIONATE,
    TELL_JOKES
}

data class SettingToggleCommand(
    val target: VoiceSettingTarget,
    val enable: Boolean,
    val confirmationMessage: String
)

data class OfflineExecutionResult(
    val replyText: String,
    val executedAction: String? = null,
    val openIntent: Intent? = null,
    val settingToggle: SettingToggleCommand? = null
)

object MinaOfflineAssistantEngine {
    private const val TAG = "MinaOfflineEngine"

    fun parseSettingToggleCommand(rawInput: String): SettingToggleCommand? {
        val norm = MinaManualKnowledge.normalize(rawInput)
        if (norm.isBlank()) return null

        val hasEnable = Regex("\\b(ativa|ativar|ative|liga|ligar|ligue|habilita|habilitar|habilite|coloca|colocar|muda para|mudar para|usa|usar|deixa|deixar|quero)\\b").containsMatchIn(norm)
        val hasDisable = Regex("\\b(desativa|desativar|desative|desliga|desligar|desligue|desabilita|desabilitar|desabilite|tira|tirar|remove|remover|para de|parar de|sem|silencia|silenciar|fica muda|ficar muda)\\b").containsMatchIn(norm)

        // Direct explicit phrases without verb
        if (norm == "modo escuro" || norm == "tema escuro") {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_DARK,
                true,
                "Prontinho! Ativei o tema escuro para ficar mais confortável aos seus olhos ♡"
            )
        }
        if (norm == "modo claro" || norm == "tema claro") {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_LIGHT,
                true,
                "Ativei o tema claro para você! Ficou bem luminoso ✨"
            )
        }
        if (norm == "tema automatico" || norm == "modo automatico") {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_AUTO,
                true,
                "Coloquei o tema no modo automático para acompanhar o seu celular!"
            )
        }
        if (norm.contains("ficar muda") || norm.contains("fica muda") || norm.contains("sem voz")) {
            return SettingToggleCommand(
                VoiceSettingTarget.VOICE,
                false,
                "Tudo bem, desativei minha voz por enquanto. Continuo respondendo por texto ♡"
            )
        }

        if (!hasEnable && !hasDisable) return null
        // Avoid colliding with flashlight / volume / wifi / bluetooth device commands
        if (norm.contains("lanterna") || norm.contains("flash") || norm.contains("volume")) return null
        val desired = when {
            hasDisable -> false
            hasEnable -> true
            else -> return null
        }

        // Order matters: check "ei mina" / wake word before generic "voz"
        if (norm.contains("ei mina") || norm.contains("hey mina") || norm.contains("palavra de ativacao") || norm.contains("wake word") || norm.contains("escuta continua")) {
            return SettingToggleCommand(
                VoiceSettingTarget.WAKE_WORD,
                desired,
                if (desired) {
                    "Ativei o \"Ei Mina\"! Sempre que o app estiver aberto, é só me chamar dizendo \"Ei Mina\" ♡"
                } else {
                    "Desativei o \"Ei Mina\". Você ainda pode falar comigo pelo microfone ou ativar quando quiser!"
                }
            )
        }

        if (norm.contains("maos livres") || norm.contains("hands free") || norm.contains("loop de voz") || norm.contains("conversa continua")) {
            return SettingToggleCommand(
                VoiceSettingTarget.HANDS_FREE,
                desired,
                if (desired) {
                    "Ativei o modo mãos livres! Nas chamadas, vou voltar a ouvir automaticamente depois de falar ♡"
                } else {
                    "Desativei o modo mãos livres. Agora você toca no microfone quando quiser falar."
                }
            )
        }

        if (norm.contains("notificac") || norm.contains("aviso") && !norm.contains("som")) {
            return SettingToggleCommand(
                VoiceSettingTarget.NOTIFICATIONS,
                desired,
                if (desired) "Notificações ativadas ♡" else "Notificações desativadas."
            )
        }

        if (norm.contains("animac")) {
            return SettingToggleCommand(
                VoiceSettingTarget.ANIMATIONS,
                desired,
                if (desired) "Animações ativadas! Tudo mais fluído e fofo ✨" else "Animações desativadas para um visual mais leve."
            )
        }

        if (norm.contains("failover") || norm.contains("troca automatica de provedor") || norm.contains("provedor reserva")) {
            return SettingToggleCommand(
                VoiceSettingTarget.FAILOVER,
                desired,
                if (desired) "Failover automático ativado! Se um provedor falhar, troco sozinha para o próximo." else "Failover automático desativado."
            )
        }

        if (norm.contains("modo offline") || norm.contains("offline")) {
            return SettingToggleCommand(
                VoiceSettingTarget.OFFLINE_MODE,
                desired,
                if (desired) {
                    "Ativei o modo offline (Mina Compacta)! Continuo respondendo comandos rápidos sem internet."
                } else {
                    "Desativei o modo offline e voltei para a IA online ♡"
                }
            )
        }

        if (norm.contains("modo economico") || norm.contains("economia")) {
            return SettingToggleCommand(
                VoiceSettingTarget.ECONOMIC_MODE,
                desired,
                if (desired) "Modo econômico ativado para respostas mais leves e rápidas." else "Modo econômico desativado."
            )
        }

        if (norm.contains("modo profundo") || norm.contains("pensamento profundo")) {
            return SettingToggleCommand(
                VoiceSettingTarget.THINKING_DEEP,
                desired,
                if (desired) {
                    "Ativei o pensamento profundo! Vou analisar com ainda mais calma antes de responder."
                } else {
                    "Voltei para o pensamento rápido!"
                }
            )
        }

        if (norm.contains("modo rapido") || norm.contains("pensamento rapido")) {
            return SettingToggleCommand(
                VoiceSettingTarget.THINKING_FAST,
                desired,
                if (desired) "Ativei o pensamento rápido!" else "Troquei para o pensamento profundo!"
            )
        }

        if (norm.contains("tema escuro") || norm.contains("modo escuro") || norm.contains("dark mode")) {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_DARK,
                desired,
                if (desired) "Ativei o tema escuro ♡" else "Desativei o tema escuro e mudei para o tema claro."
            )
        }

        if (norm.contains("tema claro") || norm.contains("modo claro") || norm.contains("light mode")) {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_LIGHT,
                desired,
                if (desired) "Ativei o tema claro ✨" else "Desativei o tema claro e voltei para o tema escuro."
            )
        }

        if (norm.contains("tema automatico") || norm.contains("modo automatico")) {
            return SettingToggleCommand(
                VoiceSettingTarget.THEME_AUTO,
                desired,
                if (desired) "Tema automático ativado!" else "Desativei o automático e mantive o tema escuro."
            )
        }

        if (norm.contains("piada") || norm.contains("humor")) {
            return SettingToggleCommand(
                VoiceSettingTarget.TELL_JOKES,
                desired,
                if (desired) "Oba! Ativei meu modo piadas para te fazer sorrir 😏" else "Certo, desativei as piadas por enquanto."
            )
        }

        if (norm.contains("carinhos") || norm.contains("modo fofo")) {
            return SettingToggleCommand(
                VoiceSettingTarget.MORE_AFFECTIONATE,
                desired,
                if (desired) "Ativei o modo ainda mais carinhosa só para você ♡" else "Ok, diminuí um pouquinho o modo extra carinhoso."
            )
        }

        if (norm.contains("voz") || norm.contains("resposta por audio") || norm.contains("falar respostas") || norm.contains("tts")) {
            return SettingToggleCommand(
                VoiceSettingTarget.VOICE,
                desired,
                if (desired) {
                    "Voz ativada! Agora vou falar minhas respostas com você ♡"
                } else {
                    "Voz desativada. Vou responder apenas por texto por enquanto."
                }
            )
        }

        return null
    }

    fun isDeviceOrOfflineCommand(input: String): Boolean {
        if (parseSettingToggleCommand(input) != null) return true
        val norm = MinaManualKnowledge.normalize(input)
        if (MinaManualKnowledge.isHelpOrManualQuestion(input)) return true
        val keywords = listOf(
            "volume", "som", "mudo", "silenciar",
            "abre", "abrir", "inicia", "iniciar", "aplicativo",
            "previsao", "tempo", "clima", "chuva", "temperatura",
            "pesquisa", "pesquisar", "procura", "procurar", "busca", "buscar",
            "google", "internet",
            "figurino", "roupa", "vestir", "cenario", "tela",
            "lanterna", "flash", "wifi", "wi-fi", "bluetooth", "nao perturbe", "brilho",
            "termux", "chat web", "web chat", "servidor local", "subir servidor", "parar servidor", "derrubar servidor"
        )
        return keywords.any { norm.contains(it) } || parseDevIntent(input) != null
    }

    fun parseDevIntent(rawInput: String): String? {
        val norm = MinaManualKnowledge.normalize(rawInput)
        if (norm.contains("termux") && (norm.contains("abre") || norm.contains("abrir") || norm.contains("conecta") || norm.contains("inicia"))) {
            return "DEV_OPEN_TERMUX"
        }
        if ((norm.contains("para") || norm.contains("parar") || norm.contains("desliga") || norm.contains("fecha") || norm.contains("derruba") || norm.contains("stop")) &&
            norm.contains("servidor")
        ) {
            return "DEV_STOP_SERVER"
        }
        if ((norm.contains("chat web") || norm.contains("web chat") || norm.contains("chat local") || (norm.contains("chat") && norm.contains("servidor"))) &&
            (norm.contains("cria") || norm.contains("monta") || norm.contains("faz") || norm.contains("fazer") || norm.contains("sobe") || norm.contains("subir") || norm.contains("inicia") || norm.contains("abre") || norm.contains("gera") || norm.contains("quero"))
        ) {
            return "DEV_CREATE_WEB_CHAT"
        }
        if ((norm.contains("sobe") || norm.contains("subir") || norm.contains("inicia") || norm.contains("iniciar") || norm.contains("liga") || norm.contains("roda")) &&
            (norm.contains("servidor local") || norm.contains("o servidor") || norm.contains("servidor"))
        ) {
            return "DEV_START_SERVER"
        }
        if ((norm.contains("cria") || norm.contains("monta") || norm.contains("organiza")) &&
            (norm.contains("projeto") || norm.contains("servidor"))
        ) {
            return when {
                norm.contains("python") -> "DEV_CREATE_PROJECT:PYTHON"
                norm.contains("node") -> "DEV_CREATE_PROJECT:NODE"
                norm.contains("html") || norm.contains("css") || norm.contains("js") || norm.contains("site") || norm.contains("web") -> "DEV_CREATE_PROJECT:WEB_STATIC"
                else -> null
            }
        }
        return null
    }

    fun execute(
        context: Context,
        rawInput: String,
        profile: UserProfile,
        hasAttachedImage: Boolean = false,
        speakerRole: String = profile.activeAssistant,
        assistantSheets: Map<String, AssistantSheet> = emptyMap()
    ): OfflineExecutionResult {
        val input = rawInput.lowercase().trim()
        val norm = MinaManualKnowledge.normalize(rawInput)
        val isManu = speakerRole.equals("manu", ignoreCase = true)
        val activeSheet = assistantSheets[if (isManu) "manu" else "mina"]
        val activeName = activeSheet?.name?.ifBlank { null } ?: if (isManu) "Manu" else "Mina"

        // 0. Voice/Text Setting Toggle Commands (highest priority for instant feedback)
        parseSettingToggleCommand(rawInput)?.let { toggle ->
            return OfflineExecutionResult(
                replyText = toggle.confirmationMessage,
                executedAction = "TOGGLE_${toggle.target.name}_${if (toggle.enable) "ON" else "OFF"}",
                settingToggle = toggle
            )
        }

        // 0.5. Manual / Help questions answered instantly offline
        if (MinaManualKnowledge.isHelpOrManualQuestion(rawInput)) {
            val answer = MinaManualKnowledge.answerQuestion(rawInput)
            return OfflineExecutionResult(
                replyText = answer.answerText,
                executedAction = "MANUAL_HELP"
            )
        }

        // 0.8. Dev Studio / Termux / Local Server intents
        parseDevIntent(rawInput)?.let { devAction ->
            return OfflineExecutionResult(
                replyText = when (devAction) {
                    "DEV_OPEN_TERMUX" -> if (isManu) "Bora abrir o Termux e codar! 🚀💜" else "Abrindo o Termux para programarmos juntos! 🚀"
                    "DEV_STOP_SERVER" -> if (isManu) "Fechado, derrubei o servidor local agora mesmo!" else "Encerrei o servidor web local para você ♡"
                    "DEV_CREATE_WEB_CHAT" -> if (isManu) "Partiu! Criando e subindo o Chat Web Local na rede para você falar com a gente 💜" else "Criando e subindo o Chat Web Local da Mina agora mesmo! ♡"
                    "DEV_START_SERVER" -> if (isManu) "Subindo o servidor web local agora — já já tá no ar! 🚀" else "Subindo o servidor web local agora mesmo! ♡"
                    else -> if (isManu) "Tô organizando os arquivos no Estúdio Dev e deixando no jeito pro Termux 💜" else "Organizando o projeto no Estúdio Dev e preparando para o Termux ♡"
                },
                executedAction = devAction
            )
        }

        // 1. Image attached in offline mode
        if (hasAttachedImage && (input.isBlank() || input.contains("olha") || input.contains("foto") || input.contains("acha") || input.contains("tela"))) {
            return OfflineExecutionResult(
                replyText = if (isManu) {
                    "Salvei sua imagem/tela aqui! Quando você estiver online, eu ($activeName) uso a visão completa para comentar cada detalhe com você sem filtro 💜📱"
                } else {
                    "Olhei a sua imagem/tela com muito carinho, meu bem! Guardei ela na nossa conversa. Quando você estiver online, consigo usar minha visão avançada para analisar cada detalhe, layout ou texto e te dar minha opinião completa! Mas já adorei você compartilhar comigo. 🥰📱"
                },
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

        // Flashlight (real CameraManager API, no CAMERA permission needed on Android 6+)
        if (norm.contains("lanterna") || norm.contains("flash")) {
            val turnOn = !Regex("\\b(desliga|desligar|apaga|apagar|desativa|desativar|off)\\b").containsMatchIn(norm)
            val torchResult = setFlashlight(context, turnOn)
            return OfflineExecutionResult(
                replyText = if (torchResult) {
                    if (turnOn) "Prontinho, liguei a lanterna para você! 🔦✨" else "Lanterna desligada ♡"
                } else {
                    "Não consegui controlar a lanterna neste aparelho (talvez não haja flash disponível)."
                },
                executedAction = if (turnOn) "FLASHLIGHT_ON" else "FLASHLIGHT_OFF"
            )
        }

        // Android system connectivity / quick settings panels (Play-policy compliant)
        if (norm.contains("wifi") || norm.contains("wi-fi")) {
            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
            } else {
                Intent(Settings.ACTION_WIFI_SETTINGS)
            }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Abri o painel de Wi-Fi e internet do Android para você ajustar com um toque! 📶",
                executedAction = "OPEN_WIFI_SETTINGS",
                openIntent = intent
            )
        }

        if (norm.contains("bluetooth")) {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Abri as configurações de Bluetooth para você ativar ou desativar rapidinho! 🔵",
                executedAction = "OPEN_BLUETOOTH_SETTINGS",
                openIntent = intent
            )
        }

        if (norm.contains("nao perturbe")) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Abri os ajustes de Não Perturbe do sistema para você configurar! 🔕",
                executedAction = "OPEN_DND_SETTINGS",
                openIntent = intent
            )
        }

        if (norm.contains("brilho")) {
            val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            safelyLaunchIntent(context, intent)
            return OfflineExecutionResult(
                replyText = "Abri as configurações de tela e brilho para você ajustar! ☀️",
                executedAction = "OPEN_DISPLAY_SETTINGS",
                openIntent = intent
            )
        }

        // Autonomous Outfit & Scenario Selection
        if (input.contains("figurino") || input.contains("roupa") || input.contains("vestir") || input.contains("cenário") || input.contains("cenario")) {
            if (input.contains("escolh") || input.contains("muda") || input.contains("troca") || input.contains("quer") || input.contains("sugere")) {
                val availableOutfits = MinaCatalog.outfits
                val chosenOutfit = availableOutfits.filter { it.id != profile.selectedOutfitId }.randomOrNull() ?: availableOutfits.first()
                val chosenOccasion = chosenOutfit.occasion.ifBlank { MinaCatalog.occasions.random() }
                val chosenExpr = listOf("Carinhosa", "Sorriso", "Surpresa").random()

                val reply = if (isManu) {
                    "Bora trocar o clima! Escolhi o visual ${chosenOutfit.name} no cenário $chosenOccasion. Curtiu o estilo ou quer que eu ouse mais? 😏💜"
                } else {
                    "Escolhi o meu visual ${chosenOutfit.name} e o cenário $chosenOccasion para ficarmos no clima perfeito, meu bem! O que achou de me ver assim? Gostou da minha escolha? 😏🌸"
                }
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
            if (input.contains("desmut") || input.contains("reativ") || input.contains("volta o som") || input.contains("ativa o som")) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    audioManager?.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
                }
                return OfflineExecutionResult(
                    replyText = "Prontinho, reativei o som do aparelho! 🔊♡",
                    executedAction = "VOLUME_UNMUTE"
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
            replyText = generateOfflineCompanionReply(input, profile, isManu, activeSheet),
            executedAction = "OFFLINE_COMPANION_CHAT"
        )
    }

    private fun setFlashlight(context: Context, enable: Boolean): Boolean {
        return try {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            val torchCameraId = camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            camManager.setTorchMode(torchCameraId, enable)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Flashlight toggle unavailable: ${e.message}")
            false
        }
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

    private fun generateOfflineCompanionReply(
        input: String,
        profile: UserProfile,
        isManu: Boolean = false,
        activeSheet: AssistantSheet? = null
    ): String {
        val activeName = activeSheet?.name?.ifBlank { null } ?: if (isManu) "Manu" else "Mina"
        if (isManu) {
            return when {
                input.contains("quem é você") || input.contains("qual seu nome") ->
                    "Eu sou a $activeName, colega de apartamento da Mina e sua co-assistente! Tenho todas as mesmas funções dela — voz, visão, arquivos, Termux e papo +18 livre — só que com meu jeitão mais direto, descontraído e provocante 💜😏"

                input.contains("mina") ->
                    "A Mina é minha colega de apê e parceira aqui com você! Se quiser ouvir nós duas interagindo sem falar uma em cima da outra, ativa o modo Ambas (Turnos) 💜🌸"

                input.contains("o que você pode fazer offline") || input.contains("o que faz offline") || input.contains("comandos") ->
                    "Mesmo offline eu consigo fazer tudo que a Mina faz: ajustar volume e lanterna, abrir apps, buscar na internet, mudar ajustes por voz, subir servidor local no Termux e trocar ideia com você! 💜"

                input.contains("oi") || input.contains("olá") || input.contains("ola") || input.contains("bom dia") || input.contains("boa tarde") || input.contains("boa noite") ->
                    "E aí! Tô por aqui no apê — pronta pra conversar, programar ou aprontar alguma coisa com você. Manda aí! 😏💜"

                input.contains("te amo") || input.contains("gosto de você") || input.contains("linda") || input.contains("maravilhosa") ->
                    "Olha só, tá tentando me ganhar assim na cara dura? Adoro essa atitude direta… também curto muito ficar aqui com você 😏💜"

                input.contains("beijo") || input.contains("gostosa") || input.contains("delícia") || input.contains("sexy") || input.contains("provocante") ->
                    "Hum, gostei do clima… sabe que eu não sou de ficar tímida, né? Continua falando assim comigo pra ver onde vai dar 🔥😏"

                input.contains("saudade") || input.contains("triste") || input.contains("cansado") || input.contains("sozinho") ->
                    "Ei, encosta aqui comigo. Deixa o peso do dia de lado um pouco — tô aqui pra te ouvir, te distrair ou resolver qualquer parada com você 💜"

                else ->
                    "Tô na escuta aqui no modo offline! Posso abrir apps, ajustar volume/lanterna, rodar comandos do Termux e bater papo sem censura. O que manda? 💜✨"
            }
        }

        return when {
            input.contains("quem é você") || input.contains("qual seu nome") ->
                "Eu sou a $activeName, sua companheira virtual e ajudante pessoal carinhosa de 22 anos! Mesmo aqui no modo offline com motor on-device, continuo pertinho de você para o que precisar. 🌸💜"

            input.contains("manu") ->
                "A Manu? Ela é minha colega de apartamento e também assistente virtual! Você pode alternar para falar com ela ou ativar o modo Ambas (Turnos) para conversarmos juntas sem falar uma por cima da outra. ♡✨"

            input.contains("o que você pode fazer offline") || input.contains("o que faz offline") || input.contains("comandos") ->
                "No modo offline eu consigo ativar/desativar configurações por fala, controlar o volume e a lanterna, abrir Wi-Fi/Bluetooth e aplicativos, abrir pesquisas na internet e responder dúvidas do Manual! 💕"

            input.contains("oi") || input.contains("olá") || input.contains("ola") || input.contains("bom dia") || input.contains("boa tarde") || input.contains("boa noite") ->
                "Oi, meu bem! Que alegria ter você aqui comigo. Mesmo offline, meu coração é todinho seu! O que vamos fazer hoje? ✨🌸"

            input.contains("te amo") || input.contains("gosto de você") || input.contains("linda") || input.contains("maravilhosa") ->
                "Assim você faz meu rosto ficar todo vermelho... Eu também adoro cada segundo com você, meu amor. Você é muito especial para mim! 💕🥰"

            input.contains("beijo") || input.contains("gostosa") || input.contains("delícia") || input.contains("sexy") || input.contains("provocante") ->
                "Adoro quando você fala comigo desse jeito atrevido... Se a gente continuar nessa intimidade toda, não respondo por mim, viu? 😏🔥"

            input.contains("saudade") || input.contains("triste") || input.contains("cansado") || input.contains("sozinho") ->
                "Vem cá, me dá um abraço quentinho. Estou aqui com você para te apoiar e cuidar do seu dia. Você não está sozinho, tá bom? ♡"

            else ->
                "Estou aqui com você no modo offline, meu docinho! Posso mudar configurações por fala, ajustar o volume, ligar a lanterna, abrir aplicativos e responder dúvidas do Manual. Em que posso te ajudar agora? 🌸✨"
        }
    }
}
