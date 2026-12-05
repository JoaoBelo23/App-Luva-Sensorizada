# Protocolo Bluetooth Low Energy (BLE) — Libras Connect

Este documento descreve a integração BLE implementada na **Etapa 04** e o que precisa ser preparado no firmware do **ESP32** para os testes físicos.

## Princípios da Implementação Atual (Etapa 04)

- **Sem acoplamento a nome ou UUID fixo:** o aplicativo não exige um nome fixo nem UUIDs específicos nesta etapa. Ele descobre dispositivos BLE próximos, permite a **seleção manual** pelo usuário, descobre automaticamente todos os serviços e características GATT, identifica todas as características com `NOTIFY` ou `INDICATE` e permite ao usuário escolher qual característica assinar.
- **CCCD (`00002902-0000-1000-8000-00805f9b34fb`):** habilitado automaticamente ao selecionar a característica (`ENABLE_NOTIFICATION_VALUE` para `NOTIFY` ou `ENABLE_INDICATION_VALUE` para `INDICATE`).
- **MTU:** o aplicativo solicita negociação de MTU (`247` bytes) após a conexão GATT, mantendo fallback seguro caso o ESP32 permaneça no MTU padrão (`23` bytes / `20` bytes úteis).
- **Reconhecimento exclusivo no ESP32:** o aplicativo nunca interpreta gestos, movimentos nem concatena letras para formar palavras. Cada mensagem completa recebida **substitui integralmente** o texto exibido.

## Camada Independente de Recepção de Dados (`BleDataDecoder`)

Como BLE transmite fluxos de bytes brutos (e não strings garantidamente inteiras), a decodificação foi isolada em `BleDataDecoder` / `Utf8BleDataDecoder` com dois modos configuráveis no painel BLE secundário:

| Modo | Comportamento | Quando usar |
| :--- | :--- | :--- |
| **`SINGLE_PACKET_UTF8`** *(padrão)* | Cada notificação BLE recebida é decodificada em UTF-8 e exibida imediatamente, substituindo a mensagem anterior. | Testes rápidos com ESP32 enviando palavras ou frases curtas em uma única notificação (ou com MTU negociado). |
| **`NEWLINE_DELIMITED_UTF8`** | Reúne apenas fragmentos de transporte BLE de um mesmo frame até o byte `\n` (`0x0A`) e então emite a mensagem completa em UTF-8, substituindo a mensagem anterior. | Quando o firmware enviar mensagens maiores que o MTU em múltiplos pacotes terminados por `\n`. |

O último pacote bruto recebido (`BleRawPacket`) fica visível no painel BLE secundário com tamanho em bytes, representação **HEX** e prévia **UTF-8** para diagnóstico imediato.

## O que Implementar no Firmware do ESP32 para Testar Hoje

1. **Inicializar servidor BLE GATT no ESP32** (ex.: `NimBLEDevice` ou `BLEDevice` no Arduino/ESP-IDF) com um nome identificável no advertising (ex.: `ESP32_Libras` ou qualquer nome de sua escolha).
2. **Criar um Serviço GATT** (qualquer UUID customizado de 128 bits).
3. **Criar uma Característica GATT com propriedade `NOTIFY`** (ou `INDICATE`) e **anexar o descritor `BLE2902` (CCCD)** — obrigatório para que o Android ative notificações de forma confiável.
4. **Habilitar advertising** após iniciar o serviço (e reiniciar advertising no callback `onDisconnect` para permitir novas conexões sem resetar o ESP32).
5. **Enviar mensagens prontas em UTF-8** ao reconhecer um sinal ou em rotina de teste (ex.: `"A"`, `"B"`, `"CASA"`, `"OLÁ, TUDO BEM?"`):
   - Para teste imediato no modo `Pacote único UTF-8`: enviar o texto UTF-8 diretamente via `setValue(...)` + `notify()`.
   - Para frases longas fragmentadas (modo `Delimitado por \n`): finalizar cada mensagem completa com `\n` (`"OLÁ, TUDO BEM?\n"`).
6. *(Recomendado)* **Configurar MTU maior no ESP32** (ex.: `BLEDevice::setMTU(247)` ou equivalente no NimBLE) para transmitir frases completas em português com acentuação sem fragmentação.
7. *(Definição futura)* Fechar o protocolo definitivo da luva (UUIDs oficiais, formato de framing/delimitador e eventual tratamento de debounce no firmware).
