# Lembrete de Remédios — versão nativa (Capacitor + GitHub Actions)

Aplicativo de lembrete de remédios em português, simples, para pessoas mais velhas:
letras grandes, foto da embalagem, leitor de receita, voz lendo a dose em voz alta
("nove e meia da manhã", "duas e vinte da tarde", "oito e quarenta da noite"),
aviso ao familiar no WhatsApp quando a dose é esquecida e **alarme em tela cheia
que toca mesmo com o celular bloqueado**.

## Como funciona o alarme com a tela bloqueada

A página (`www/index.html`) agenda cada dose no `AlarmManager` do Android
através do plugin `AlarmeRemedio` (veja `www/ponte-nativa.js` e
`android/app/src/main/java/com/lukas/lembreteremedios/`):

1. Ao abrir o aplicativo, a página agenda as doses de hoje e de amanhã.
2. Na hora da dose, o `AlarmReceiver` mostra uma notificação com
   `fullScreenIntent`, que abre o `AlarmActivity` por cima da tela de bloqueio,
   com som, vibração e botões grandes (Tomei / Adiar 10 min / Pular).
3. O botão "Tomei" (ou "Pular") guarda a escolha e abre o aplicativo, que
   marca a dose como tomada.
4. Depois de reiniciar o celular, o `BootReceiver` reagenda os alarmes futuros.
5. Se o aplicativo não for aberto por um dia, o alarme reagenda a dose para o
   dia seguinte sozinho.

## Permissões — o que precisa liberar no celular

Na primeira abertura o aplicativo pede, uma vez cada:

| Permissão | Onde liberar | Para quê |
|---|---|---|
| Notificações | Pedido automático ao abrir | Mostrar o alarme |
| Alarmes exatos | Configurações > Aplicativos > Lembrete de Remédios > Alarmes e lembretes | Tocar na hora certa, mesmo em economia de bateria |
| Notificações em tela cheia | Configurações > Aplicativos > Lembrete de Remédios > Notificações > Tela cheia (Android 14+) | Abrir o alarme por cima da tela de bloqueio |
| Otimização de bateria | Configurações > Bateria > Lembrete de Remédios > Sem restrições | O Android não matar o alarme |

Sem essas permissões o aplicativo continua funcionando com ele aberto,
como na versão web. Com elas, o alarme toca com a tela bloqueada.

## Como atualizar o aplicativo

1. Edite `www/index.html` (a tela) ou `www/ponte-nativa.js` (a ponte do alarme).
2. Envie (push) para a branch `main`.
3. O GitHub Actions compila um novo APK automaticamente.
4. Baixe o APK em **Actions > Build Android APK > Artifacts** e instale no celular.

Para mudar a versão, edite `versionCode` / `versionName` em
`android/app/build.gradle`.

## Assinatura (versão final para a Play Store)

O APK desta automação é **debug** (assinado com a chave de depuração).
Para publicar na Play Store, gere uma chave de lançamento uma vez no seu
computador e guarde-a fora do repositório:

```bash
keytool -genkeypair -keystore release.keystore -alias lembrete -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 release.keystore  # cole o resultado em um Secret do repositório
```

Crie estes Secrets em **Settings > Secrets and variables > Actions**:
`ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
Depois ajuste o workflow para decodificar a chave e usar `assembleRelease`.
**Nunca envie o arquivo `.keystore` nem as senhas para o repositório.**
Se a chave for perdida, não é possível atualizar o aplicativo na Play Store
com o mesmo nome de pacote.

## Limites conhecidos

- O aviso ao familiar **não envia o WhatsApp sozinho**: abre o WhatsApp com a
  mensagem pronta, é só tocar em enviar.
- O leitor de receita usa OCR pela internet (Tesseract.js por CDN). Sem
  internet, funciona só o preenchimento manual.
- Doses de um horário que passou enquanto o celular estava desligado não são
  recuperadas; ao abrir o aplicativo elas aparecem como atrasadas.
- A voz é a do próprio celular (a mais natural instalada, em português).

## Estrutura

```
www/                        Tela do aplicativo (HTML + ponte nativa)
capacitor.config.json       appId com.lukas.lembreteremedios
android/                    Projeto Android gerado pelo Capacitor
  app/src/main/
    AndroidManifest.xml     Permissões, AlarmActivity, AlarmReceiver, BootReceiver
    java/com/lukas/lembreteremedios/
      MainActivity.java     Registra o plugin e pede as permissões
      AlarmePlugin.java     Ponte Capacitor <-> AlarmManager
      AlarmScheduler.java   Agenda, cancela e mostra o alarme
      AlarmReceiver.java    Recebe o alarme e reagenda para o dia seguinte
      BootReceiver.java     Reagenda os alarmes depois de reiniciar
      AlarmActivity.java    Tela cheia do alarme (tela de bloqueio)
      Permissoes.java       Diálogos de permissão (uma vez cada)
.github/workflows/android.yml  Compila o APK no GitHub Actions
```
