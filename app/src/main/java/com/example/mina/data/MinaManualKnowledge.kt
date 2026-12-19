package com.example.mina.data

import java.text.Normalizer
import java.util.Locale

data class ManualEntry(
    val id: String,
    val category: String,
    val title: String,
    val summary: String,
    val steps: List<String>,
    val exampleCommands: List<String> = emptyList(),
    val keywords: List<String> = emptyList()
)

data class ManualAnswer(
    val entry: ManualEntry?,
    val answerText: String,
    val suggestedCommands: List<String>
)

object MinaManualKnowledge {

    val categories: List<String> = listOf(
        "Todos",
        "Ei Mina",
        "Comandos por Fala",
        "Offline & Aparelho",
        "Tela & Anexos",
        "Memórias & IA"
    )

    val entries: List<ManualEntry> = listOf(
        ManualEntry(
            id = "wake_word",
            category = "Ei Mina",
            title = "Ativar e usar o \"Ei Mina\"",
            summary = "Chame a Mina por voz com o app aberto, parecido com o \"Ok Google\".",
            steps = listOf(
                "Toque no botão \"Ei Mina\" no topo da tela inicial ou ative em Configurações > Palavra de ativação \"Ei Mina\".",
                "Conceda a permissão de microfone quando solicitado.",
                "Fale \"Ei Mina\" sozinho para abrir a escuta, ou fale tudo junto: \"Ei Mina, aumenta o volume\" ou \"Ei Mina, desativa a voz\".",
                "Para sua privacidade e bateria, a escuta pausa automaticamente em segundo plano, durante chamadas de voz e enquanto a Mina está falando."
            ),
            exampleCommands = listOf(
                "Ei Mina",
                "Ei Mina, ativa o modo escuro",
                "Ei Mina, desativa a voz",
                "Ei Mina, aumenta o volume"
            ),
            keywords = listOf(
                "ei mina", "hey mina", "ok google", "wake", "palavra", "ativacao",
                "chamar", "escuta", "escutando", "microfone", "segundo plano", "voz"
            )
        ),
        ManualEntry(
            id = "voice_toggle_settings",
            category = "Comandos por Fala",
            title = "Ativar e desativar configurações por fala",
            summary = "Altere funções da Mina e atalhos do aparelho falando ou digitando no chat.",
            steps = listOf(
                "Você pode usar \"ativar\", \"desativar\", \"ligar\" ou \"desligar\" seguido do nome da configuração.",
                "Funciona no Chat, na Chamada de Voz e logo depois de dizer \"Ei Mina\".",
                "As mudanças são salvas automaticamente e a Mina confirma o novo estado na hora."
            ),
            exampleCommands = listOf(
                "Ativar voz",
                "Desativar voz",
                "Ativar mãos livres",
                "Desativar mãos livres",
                "Ativar notificações",
                "Desativar animações",
                "Ativar modo escuro",
                "Ativar modo claro",
                "Ativar modo econômico",
                "Ativar modo profundo",
                "Ativar modo offline",
                "Ativar failover",
                "Desativar Ei Mina"
            ),
            keywords = listOf(
                "configuracao", "configuracoes", "ativar", "desativar", "ligar", "desligar",
                "fala", "voz", "tema", "escuro", "claro", "notificacoes", "animacoes",
                "economico", "profundo", "rapido", "failover", "maos livres", "piadas", "carinhosa"
            )
        ),
        ManualEntry(
            id = "device_controls",
            category = "Offline & Aparelho",
            title = "Volume, lanterna, Wi-Fi e Bluetooth",
            summary = "Controle funções rápidas do celular mesmo sem internet.",
            steps = listOf(
                "Volume e lanterna são acionados diretamente pelo aplicativo quando compatíveis com o aparelho.",
                "Por segurança do Android, comandos de Wi-Fi, Bluetooth, Não Perturbe e Brilho abrem o painel oficial do sistema para você alternar com um toque.",
                "Também é possível abrir aplicativos instalados, pesquisar na web e ver a previsão do tempo."
            ),
            exampleCommands = listOf(
                "Aumenta o volume",
                "Abaixa o volume",
                "Silenciar som",
                "Liga a lanterna",
                "Desliga a lanterna",
                "Abrir Wi-Fi",
                "Abrir Bluetooth",
                "Previsão do tempo",
                "Abre o YouTube"
            ),
            keywords = listOf(
                "volume", "som", "mudo", "silenciar", "lanterna", "flash", "wifi", "wi-fi",
                "bluetooth", "brilho", "tela", "nao perturbe", "offline", "app", "aplicativo",
                "tempo", "clima", "chuva", "pesquisa", "google"
            )
        ),
        ManualEntry(
            id = "voice_calls",
            category = "Comandos por Fala",
            title = "Chamadas de voz e mãos livres",
            summary = "Converse em tempo real com voz feminina e jovem e loop automático.",
            steps = listOf(
                "Abra o menu \"Mina ♡\" > Conversa por Voz ou toque no ícone de telefone no Chat.",
                "Com \"Mãos livres\" ativado, a Mina volta a ouvir automaticamente logo após terminar de falar.",
                "Em Configurações > Voz e Áudio você pode ajustar o estilo (Jovem & Doce, Suave & Romântica, Alegre & Atrevida ou Natural), tom e velocidade."
            ),
            exampleCommands = listOf(
                "Ativar mãos livres",
                "Desativar mãos livres",
                "Desativar voz"
            ),
            keywords = listOf(
                "chamada", "ligacao", "maos livres", "loop", "tts", "stt", "voz feminina",
                "jovem", "tom", "velocidade", "preset", "falar"
            )
        ),
        ManualEntry(
            id = "screen_vision",
            category = "Tela & Anexos",
            title = "Ver a tela e comentar",
            summary = "Mostre o app atual, uma captura do sistema ou um print da galeria para a Mina.",
            steps = listOf(
                "Toque em \"Ver a Tela & Comentar\" no menu da tela inicial ou no ícone de olho dentro do Chat.",
                "Escolha entre capturar o app atual, capturar a tela do sistema ou selecionar um print da galeria.",
                "A Mina analisa o visual, textos e layout e responde com sua opinião."
            ),
            exampleCommands = listOf(
                "Mina, olha a minha tela"
            ),
            keywords = listOf(
                "ver tela", "print", "captura", "screenshot", "wallpaper", "aparencia", "olho", "visao"
            )
        ),
        ManualEntry(
            id = "attachments_library",
            category = "Tela & Anexos",
            title = "Imagens, PDF, Word, CSV e Biblioteca",
            summary = "Envie até 5 arquivos mistos por mensagem e reutilize documentos salvos.",
            steps = listOf(
                "No Chat, toque no botão de clipe/anexo para escolher fotos, documentos (PDF, Word, CSV e TXT) ou abrir a Biblioteca.",
                "Você pode anexar até 5 itens juntos na mesma mensagem.",
                "PDFs renderizam até 5 páginas para leitura visual e todos os documentos enviados ficam salvos na Biblioteca para reenvio rápido."
            ),
            exampleCommands = listOf(
                "Analisa esses documentos e resume os pontos principais"
            ),
            keywords = listOf(
                "anexo", "anexar", "arquivo", "pdf", "word", "docx", "csv", "txt", "planilha",
                "documento", "biblioteca", "galeria", "imagem", "foto", "multiplos", "paginas"
            )
        ),
        ManualEntry(
            id = "memories",
            category = "Memórias & IA",
            title = "Memórias automáticas",
            summary = "A Mina aprende fatos importantes das suas conversas e guarda automaticamente.",
            steps = listOf(
                "Quando você conta seu nome, aniversário, cidade, trabalho, gostos, favoritos ou pet, a Mina salva a memória automaticamente.",
                "Você vê um aviso discreto quando uma nova memória é criada.",
                "Abra \"Memórias ♡\" no menu para visualizar, editar apelido/gostos, adicionar manualmente ou apagar memórias."
            ),
            exampleCommands = listOf(
                "Meu nome é Daniel",
                "Meu jogo favorito é Hollow Knight",
                "Moro em Curitiba"
            ),
            keywords = listOf(
                "memoria", "memorias", "lembrar", "lembranca", "aprender", "fato", "gostos", "apelido"
            )
        ),
        ManualEntry(
            id = "providers_failover",
            category = "Memórias & IA",
            title = "Provedores de IA, Failover e Modelos por Tela",
            summary = "Combine Google, OpenRouter, Ollama, FreeLLMAPI e Offline com troca automática.",
            steps = listOf(
                "Acesse menu \"Mina ♡\" > Modelos de IA para configurar provedores e a ordem de failover.",
                "Use o botão \"Testar Conexão\" dentro de cada provedor para checar latência e erros.",
                "Você pode escolher um modelo específico para cada tela (Início, Chat, Voz, Quarto, Guarda-Roupa e Ver a Tela).",
                "Se um provedor falhar, a Mina alterna automaticamente para o próximo da lista — e por último usa o modo Offline."
            ),
            exampleCommands = listOf(
                "Ativar failover",
                "Desativar failover",
                "Ativar modo offline",
                "Desativar modo offline"
            ),
            keywords = listOf(
                "ia", "modelo", "modelos", "provedor", "openrouter", "ollama", "freellmapi",
                "google", "firebase", "failover", "testar conexao", "api", "chave", "por tela"
            )
        ),
        ManualEntry(
            id = "outfits_room",
            category = "Memórias & IA",
            title = "Figurinos, Modelos de Imagem e Reação de Vergonha",
            summary = "Adicione várias imagens próprias de roupas ou cenários e veja reações de timidez.",
            steps = listOf(
                "No Guarda-Roupa, toque em \"Adicionar Modelo (Roupa ou Cenário)\" para carregar suas próprias imagens da galeria.",
                "Escolha o nome, categoria, se é Roupa ou Cenário/Fundo, e o nível de reação (Comportada, Leve ou Ousada).",
                "Modelos marcados como Leve ou Ousada (ou visuais de praia/pijama) ativam reações fofas de vergonha com brilho rosado e expressão Envergonhada!",
                "Diga \"Mina, escolhe seu figurino\" no chat ou use o atalho no menu para ela escolher sozinha."
            ),
            exampleCommands = listOf(
                "Mina, escolhe seu figurino",
                "Troca de roupa e cenário"
            ),
            keywords = listOf(
                "figurino", "roupa", "guarda-roupa", "cenario", "expressao", "quarto",
                "vergonha", "envergonhada", "timida", "corada", "modelo", "imagem", "praia", "ousada"
            )
        ),
        ManualEntry(
            id = "termux_dev_studio",
            category = "Memórias & IA",
            title = "Estúdio Dev, Termux & Chat Web Local",
            summary = "Organize projetos HTML/CSS/JS, Python e Node.js, rode no Termux e suba um Chat Web local.",
            steps = listOf(
                "Abra o menu \"Mina ♡\" > Estúdio Dev & Termux (ou o ícone de terminal no Chat).",
                "Crie projetos HTML/CSS/JS, Python, Node.js ou um Chat Web Local completo com 1 toque.",
                "Suba o servidor local embutido para testar imediatamente no preview do app ou no navegador, ou envie e execute os arquivos no Termux.",
                "No Chat você também pode pedir: \"Mina, cria um chat web local para mim\" ou \"Parar servidor\"."
            ),
            exampleCommands = listOf(
                "Mina, cria um chat web local para mim",
                "Subir servidor local",
                "Parar servidor",
                "Abrir Termux"
            ),
            keywords = listOf(
                "termux", "dev", "codigo", "programar", "html", "css", "js", "javascript",
                "python", "node", "nodejs", "servidor", "chat web", "web chat", "localhost"
            )
        )
    )

    val quickQuestions: List<String> = listOf(
        "Como ativar o Ei Mina?",
        "Quais configurações posso mudar por fala?",
        "Como ver a tela?",
        "Como enviar PDF e Word?",
        "Como funciona o failover?"
    )

    fun filterEntries(category: String, query: String): List<ManualEntry> {
        val normQuery = normalize(query)
        return entries.filter { entry ->
            val matchesCat = category == "Todos" || entry.category == category
            if (!matchesCat) return@filter false
            if (normQuery.isBlank()) return@filter true
            val haystack = normalize(
                buildString {
                    append(entry.title).append(' ')
                    append(entry.summary).append(' ')
                    append(entry.steps.joinToString(" ")).append(' ')
                    append(entry.exampleCommands.joinToString(" ")).append(' ')
                    append(entry.keywords.joinToString(" "))
                }
            )
            val tokens = normQuery.split(" ").filter { it.length >= 2 }
            tokens.isEmpty() || tokens.any { haystack.contains(it) }
        }
    }

    fun isHelpOrManualQuestion(input: String): Boolean {
        val norm = normalize(input)
        val triggers = listOf(
            "manual", "ajuda", "como funciona", "como eu faco", "como faco", "como uso",
            "como usar", "como ativo", "como ativar", "como desativo", "como desativar",
            "quais comandos", "lista de comandos", "o que voce consegue fazer",
            "o que voce pode fazer", "duvida sobre o app", "duvida do app", "tutorial", "guia"
        )
        return triggers.any { norm.contains(it) }
    }

    fun answerQuestion(question: String): ManualAnswer {
        val norm = normalize(question)
        if (norm.isBlank()) {
            return ManualAnswer(
                entry = null,
                answerText = "Pergunte qualquer dúvida sobre o app — por exemplo: \"como ativar o Ei Mina?\", \"quais configurações mudo por fala?\" ou \"como enviar PDF e Word?\".",
                suggestedCommands = listOf("Ei Mina", "Ativar modo escuro", "Desativar voz")
            )
        }

        val tokens = norm
            .split(" ")
            .filter { it.length >= 2 && it !in stopWords }

        var bestEntry: ManualEntry? = null
        var bestScore = 0

        for (entry in entries) {
            var score = 0
            val titleNorm = normalize(entry.title)
            val summaryNorm = normalize(entry.summary)
            val bodyNorm = normalize(entry.steps.joinToString(" "))
            val keywordsNorm = entry.keywords.map { normalize(it) }

            if (keywordsNorm.any { it.length >= 4 && norm.contains(it) }) {
                score += 6
            }
            for (token in tokens) {
                if (keywordsNorm.any { it == token || it.contains(token) }) score += 3
                if (titleNorm.contains(token)) score += 3
                if (summaryNorm.contains(token)) score += 2
                if (bodyNorm.contains(token)) score += 1
            }

            if (score > bestScore) {
                bestScore = score
                bestEntry = entry
            }
        }

        return if (bestEntry != null && bestScore >= 3) {
            val formatted = buildString {
                append(bestEntry.title)
                append("\n\n")
                append(bestEntry.summary)
                append("\n\n")
                bestEntry.steps.forEachIndexed { idx, step ->
                    append("${idx + 1}. $step\n")
                }
                if (bestEntry.exampleCommands.isNotEmpty()) {
                    append("\nExemplos: ")
                    append(bestEntry.exampleCommands.take(4).joinToString(" • ") { "\"$it\"" })
                }
            }.trim()
            ManualAnswer(
                entry = bestEntry,
                answerText = formatted,
                suggestedCommands = bestEntry.exampleCommands.take(4)
            )
        } else {
            ManualAnswer(
                entry = null,
                answerText = "Não achei um tópico exato para \"$question\" no manual offline. Tente palavras como \"Ei Mina\", \"voz\", \"lanterna\", \"PDF\", \"tela\", \"memórias\" ou \"failover\" — ou toque abaixo para perguntar direto no Chat para a Mina!",
                suggestedCommands = listOf("Ei Mina", "Ativar voz", "Ativar modo escuro")
            )
        }
    }

    private val stopWords = setOf(
        "de", "da", "do", "das", "dos", "para", "pra", "com", "sem", "que", "como",
        "qual", "quais", "onde", "eu", "voce", "vc", "mina", "por", "em", "no", "na",
        "um", "uma", "os", "as", "se", "ao", "ou", "me", "te", "ele", "ela", "isso"
    )

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.lowercase(Locale("pt", "BR")), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
