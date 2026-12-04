# Protocolo Bluetooth Low Energy (BLE) — Libras Connect

Este documento define o contrato de comunicação entre o firmware do **ESP32** e o aplicativo Android **Libras Connect**.

## Fronteira de Responsabilidade

- O **ESP32** lê os sensores flexíveis e o MPU6050, reconhece o sinal e prepara a palavra ou frase pronta para transmissão.
- O **aplicativo** recebe o payload pronto e **substitui integralmente** o texto exibido na área de tradução (nunca concatena nem acumula letras).

## Parâmetros Preliminares (A Validar com o Firmware)

> Os valores abaixo são preliminares e serão confirmados/ajustados quando o firmware do ESP32 estiver finalizado.

| Parâmetro | Valor Preliminar | Status |
| :--- | :--- | :--- |
| Nome do dispositivo | `Luva_Libras` | Preliminar |
| Service UUID | `12345678-1234-1234-1234-123456789000` | Preliminar |
| Characteristic UUID | `12345678-1234-1234-1234-123456789001` | Preliminar |
| Mecanismo esperado | GATT `NOTIFY` com descritor CCCD (`00002902-0000-1000-8000-00805f9b34fb`) | Preliminar |
| Formato do payload | Texto simples codificado em UTF-8 | Preliminar |

## Estados da Conexão

Modelados em `com.librasconnect.domain.model.ConnectionState`:

- `Disconnected`: sem conexão ativa.
- `PermissionRequired`: permissões BLE ausentes no Android.
- `BluetoothDisabled`: adaptador Bluetooth desligado.
- `Scanning`: buscando o dispositivo da luva.
- `Connecting`: conectando ao servidor GATT e descobrindo serviços/características.
- `Connected(deviceName)`: conectado e inscrito para receber notificações.
- `Error(message)`: falha de busca, conexão, serviço ausente ou queda inesperada.

## Desacoplamento para Desenvolvimento

A camada de domínio depende apenas da interface `BleGloveClient`. Durante o desenvolvimento das interfaces e funcionalidades do app, o `SimulatedBleGloveClient` pode fornecer estados de conexão e mensagens simuladas prontas (ex.: `"A"`, `"B"`, `"CASA"`, `"BOM DIA"`) sem exigir a luva física conectada.

## Itens a Confirmar com o Firmware ESP32

- [ ] Confirmação do nome anunciado (`Luva_Libras`) e presença do Service UUID no advertising packet.
- [ ] Confirmação dos UUIDs de serviço e característica.
- [ ] Confirmação de propriedade `NOTIFY` e descritor `BLE2902`.
- [ ] Suporte a negociação de MTU (> 23 bytes) para frases com mais de 20 bytes UTF-8.
- [ ] Presença ou não de delimitador (`\n` / `\r` / `\0`) no final das mensagens.
