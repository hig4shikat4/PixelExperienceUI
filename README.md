# Pixel Experience UI

App Android (Kotlin + Jetpack Compose + Material 3 Expressive) que reproduz a experiência de interface do Google Pixel / Android 16, com funcionalidades reais.

- **minSdk 31** (cores dinâmicas Material You) · **targetSdk 36** · **compileSdk 37**
- Permissões de Bluetooth e ajuste de áudio declaradas; o acesso Bluetooth é solicitado em tempo de execução.
- Toolchain: **AGP 9.1.1**, **Gradle 9.3.1**, Kotlin integrado do AGP (**2.2.10**) e Compose Compiler **2.2.10**
- Material 3 Expressive: **1.5.0-beta02**
- Tipografia: pede *Google Sans* ao sistema (existe nos Pixels) e cai em `sans-serif` nos demais aparelhos
- Tema claro/escuro automático, cores dinâmicas, formas arredondadas, movimento `MotionScheme.expressive()` e springs

## Como abrir e rodar

1. Abra a pasta no **Android Studio** com suporte a AGP 9.1.1 e instale o Android SDK Platform 37.
2. Para compilar localmente, use Gradle 9.3.1 e JDK 17. O workflow do GitHub Actions já prepara essas versões.
3. Rode em um aparelho Android 12+ e conceda somente as permissões dos módulos que pretende usar.

> O projeto usa o Kotlin integrado ao AGP 9+; por isso, o plugin `org.jetbrains.kotlin.android` não é aplicado separadamente.
> O Material 3 Expressive está na versão beta 1.5.0-beta02 e requer compileSdk 37.

## Módulos

### Pixel Lock Screen (`lockscreen/`)
| Recurso | Implementação real |
|---|---|
| Relógio empilhado, troca animada | `StackedClock` + `AnimatedContent`, formato 12/24 h do sistema |
| Data e clima | Open-Meteo (sem chave), localização aproximada (`ACCESS_COARSE_LOCATION`), cache de 20 min |
| Material You | `dynamicColorScheme` + fundo "aurora" animado com as cores do tema |
| Atalhos personalizáveis | Qualquer app com ícone de launcher; padrão = discador e câmera |
| Notificações | Só os ícones pequenos, via `NotificationListenerService` |
| Desbloqueio | Arrastar para cima → `KeyguardManager.requestDismissKeyguard` (PIN/biometria do sistema) |
| Abrir ao ligar a tela | `LockScreenService` (`ACTION_SCREEN_ON`) + `showWhenLocked`/`turnScreenOn` |

### Pixel Status Bar (`statusbar/`)
Relógio, ícones de notificação, tipo de rede (5G/4G), barras de sinal, Wi-Fi com nível, Bluetooth, VPN, alarme, Não perturbar, vibrar/silencioso, modo avião e bateria em pílula (carregando / economia / baixa).
Dados via `BroadcastReceiver`, `ConnectivityManager.NetworkCallback` e `TelephonyCallback`.

### Pixel Volume Panel (`volume/`)
- Sliders de mídia, chamada, toque/notificações e alarme (`AudioManager.setStreamVolume`, `adjustStreamVolume`, ringer mode).
- Mudanças externas de volume são observadas com `ContentObserver` em `Settings.System`.
- Pílula vertical compacta → painel expandido "Som e vibração", auto-ocultar, toque fora fecha, háptico por passo.
- **AccessibilityService apenas para interceptar as teclas de volume** (`flagRequestFilterKeyEvents`), sem ler conteúdo da tela. O painel é uma janela `TYPE_ACCESSIBILITY_OVERLAY`.

## Limites do Android (não são bugs)

- **Tela de bloqueio**: apps de terceiros não substituem o keyguard. A tela Pixel aparece por cima e o keyguard real continua autenticando. A abertura automática depende de "Exibir sobre outros apps" (janela de 1×1 px para a exceção de Activity em segundo plano).
- **Barra de status**: não há API para alterar a barra real. O módulo desenha uma janela sobreposta; com "Cobrir a barra do sistema" ela fica opaca. Não some sozinha em vídeo/jogos em tela cheia.
- **Volume**: interceptar as teclas também as captura em apps que as usam como botão (câmera, jogos). Alterar para silencioso exige acesso a "Não perturbar".
- Em Android 14+ os serviços em primeiro plano usam `specialUse` (justificativa no manifesto) — se publicar na Play Store, será necessário declarar o uso no Play Console, assim como o uso do AccessibilityService.

## Próximos passos sugeridos
Extrair strings para `strings.xml` (+ inglês), Quick Settings Tile para abrir o painel de volume, ocultar a barra em tela cheia, ícones de clima vetoriais, testes de UI/Compose.


## Compilar pelo GitHub Actions

O repositório inclui um workflow em `.github/workflows/android.yml`.

1. Envie os arquivos do projeto para um repositório no GitHub.
2. Abra a aba **Actions** do repositório.
3. Se necessário, habilite os workflows.
4. Selecione **Build Android APK** e clique em **Run workflow**. Também há compilação automática ao enviar alterações para `main` ou `master`.
5. Quando a execução terminar, abra a execução e baixe o artefato **PixelExperienceUI-debug** na seção **Artifacts**.

O ZIP do artefato contém `app-debug.apk`, pronto para instalação em dispositivos compatíveis. Esta é uma compilação debug, não uma versão assinada para publicação na Play Store.
