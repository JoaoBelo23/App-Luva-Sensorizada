# Requisitos — Libras Connect

## Requisitos Funcionais (RF)

| ID | Descrição | Escopo |
| :--- | :--- | :--- |
| **RF-01** | Conectar e desconectar com a luva inteligente via Bluetooth Low Energy (com suporte a fonte simulada durante o desenvolvimento). | MVP |
| **RF-02** | Exibir indicador visual claro do estado atual da conexão. | MVP |
| **RF-03** | Receber palavras ou frases prontas enviadas pelo ESP32 (sem reconhecimento de gestos no app). | MVP |
| **RF-04** | Exibir a mensagem recebida em área central com tipografia grande e legível, **substituindo integralmente** a mensagem anterior a cada novo recebimento (sem concatenação ou acúmulo). | MVP |
| **RF-05** | Permitir expandir a área de tradução para modo tela cheia e retornar ao modo normal. | MVP |
| **RF-06** | Reproduzir o texto exibido via Android `TextToSpeech` em `pt-BR` **exclusivamente** por solicitação manual do usuário (nunca automaticamente ao receber mensagem). | MVP |
| **RF-07** | Acionar a vibração do próprio smartphone sincronizada ao estado real do TTS (iniciar quando a fala começar e parar imediatamente ao terminar, falhar ou ser cancelada). | MVP |
| **RF-08** | Manter espaço reservado na interface para futura funcionalidade de apresentação de vídeos em Libras, conforme a referência visual oficial. | MVP (placeholder visual) |

## Requisitos Não Funcionais (RNF)

- **RNF-01 (Plataforma):** Exclusivamente Android nativo (`minSdk = 26`, Kotlin + Jetpack Compose).
- **RNF-02 (Fidelidade Visual):** A UI deve reproduzir fielmente a imagem oficial do Stitch (cores, proporções, espaçamentos, botões, hierarquia e disposição vertical).
- **RNF-03 (Arquitetura):** Baixo acoplamento entre UI, domínio, Bluetooth, áudio e vibração; sem backend ou banco de dados nesta versão.
- **RNF-04 (Segurança Háptica):** A vibração nunca pode ficar travada ativa caso a fala seja interrompida, dê erro ou o app vá para segundo plano.
- **RNF-05 (Testabilidade):** Regras de substituição de mensagem, estado de conexão e sincronização áudio+vibração devem ser testáveis em JVM sem hardware físico.
