# Requisitos — Libras Connect

## Requisitos Funcionais (RF)

| ID | Descrição | Escopo |
| :--- | :--- | :--- |
| **RF-01** | Descobrir dispositivos BLE próximos, permitir seleção manual do ESP32, descobrir e selecionar características `NOTIFY`/`INDICATE` e desconectar com segurança. | MVP (implementado e validado) |
| **RF-02** | Exibir indicador visual claro do estado atual da conexão Bluetooth. | MVP (implementado e validado) |
| **RF-03** | Receber palavras ou frases prontas enviadas pelo ESP32 (sem reconhecimento de gestos no app). | MVP (implementado e validado) |
| **RF-04** | Exibir a mensagem recebida em área central com tipografia grande e legível, **substituindo integralmente** a mensagem anterior a cada novo recebimento (sem concatenação ou acúmulo). | MVP (implementado e validado) |
| **RF-05** | Permitir expandir a área de tradução para modo tela cheia e retornar ao modo normal preservando a mensagem atual. | MVP (implementado e validado) |
| **RF-06** | Oferecer controle toggle **ON/OFF** de áudio (iniciando em **OFF**). Quando **ON**, reproduzir automaticamente via Android `TextToSpeech` (`pt-BR`) apenas mensagens novas recebidas após a ativação, sem repetir a mensagem anterior já exibida e interrompendo falas em andamento se chegar mensagem mais recente. | MVP (implementado e validado) |
| **RF-07** | Acionar a vibração do próprio smartphone sincronizada ao estado real da fala do TTS (iniciar quando a reprodução começar e parar imediatamente ao terminar, falhar, ser interrompida, desativar o áudio ou ir para segundo plano). | MVP (implementado e validado) |
| **RF-08** | Manter espaço reservado na interface para futura funcionalidade de apresentação de vídeos em Libras, conforme a referência visual oficial. | MVP (placeholder visual) |

## Requisitos Não Funcionais (RNF)

- **RNF-01 (Plataforma):** Exclusivamente Android nativo (`minSdk = 26`, `targetSdk = 35`, Kotlin + Jetpack Compose).
- **RNF-02 (Fidelidade Visual):** A UI deve reproduzir fielmente a imagem oficial do Stitch (cores, proporções, espaçamentos, botões, hierarquia e disposição vertical) e utilizar o ícone oficial com Adaptive Icon.
- **RNF-03 (Arquitetura):** Baixo acoplamento entre UI, domínio, Bluetooth, áudio e vibração; sem backend ou banco de dados nesta versão.
- **RNF-04 (Segurança Háptica e Ciclo de Vida):** A vibração nunca pode ficar presa ativa nem operar de forma contínua/independente da fala.
- **RNF-05 (Testabilidade):** Regras de substituição de mensagem, estados BLE, decodificação de pacotes e sincronização áudio+vibração verificadas por testes unitários em JVM sem depender de hardware físico.

## Diretrizes para Próxima Funcionalidade — Representação Visual em Libras (Planejamento Futuro)

> Funcionalidade registrada para planejamento em etapa futura — **não implementada no MVP atual**.

- **Objetivo:** exibir na área inferior reservada (`Vídeos em Libras`) vídeos dos sinais em Libras correspondentes às palavras ou frases reconhecidas e enviadas pela luva.
- **Papel complementar:** a representação visual em Libras deve complementar a leitura textual e a síntese de voz (`pt-BR`), ampliando a acessibilidade da comunicação.
- **Qualidade do acervo:** não utilizar vídeos genéricos nem animações improvisadas. A implementação deverá ser planejada a partir de uma fonte confiável de vídeos em Libras ou de um conjunto próprio de sinais previamente gravados e validados.
- **Fora de escopo neste momento:** não implementar reconhecimento de voz (conversão de fala em texto / Speech-to-Text).
