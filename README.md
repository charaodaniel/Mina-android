# Mina — Sua companheira virtual ♡

Aplicativo Android em Kotlin e Jetpack Compose para conversar e interagir com a Mina, sua companheira virtual com inteligência artificial, memórias afetivas, interação por voz, personalização de personalidade/aparência e quarto virtual imersivo.

## Funcionalidades
- **Início & Quarto Virtual**: Saudação dinâmica, visual personalizado e interações rápidas (`Acariciar`, `Presente`, `Conversar`).
- **Conversa por Texto e Voz**: Respostas em streaming em tempo real via Firebase AI Logic (Gemini), reconhecimento de voz (`SpeechRecognizer`) e fala em português (`TextToSpeech`).
- **Personagem & Guarda-Roupa**: Seleção de roupas (`Pijama Sakura`, `Cardigã Lavanda`, `Kimono Sakura`, etc.), ocasiões e expressões.
- **Memórias & Personalidade**: Apelido carinhoso, lista de interesses, momentos marcantes, sliders de personalidade (`Carinho`, `Brincadeira`, `Timidez`, `Iniciativa`) e escolha de modelo Gemini.
- **Sincronização em Nuvem**: Autenticação Google com Credential Manager e persistência em tempo real via Cloud Firestore com Firebase App Check.

## Tecnologias
- Kotlin & Jetpack Compose (Material Design 3)
- Firebase AI Logic (Gemini), Firebase Firestore, Firebase Auth & App Check
- Jetpack Navigation Compose & Credential Manager
