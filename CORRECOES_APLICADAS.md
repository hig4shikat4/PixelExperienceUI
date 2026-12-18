# Correções aplicadas

Esta cópia parte do ZIP inicial do PixelExperienceUI. As alterações foram feitas sem remover os módulos existentes.

## Build e dependências

- Atualizado Android Gradle Plugin para 9.1.1.
- Atualizado Gradle para 9.3.1.
- Migrado para o Kotlin integrado do AGP 9; removido `org.jetbrains.kotlin.android`.
- Mantido o Compose Compiler Gradle Plugin em Kotlin 2.2.10.
- Atualizado `compileSdk` para 37, mantendo `targetSdk` 36 e `minSdk` 31.
- Fixada a dependência Material 3 em 1.5.0-beta02 para disponibilizar `MaterialExpressiveTheme` e `MotionScheme.expressive()`.
- Atualizado o workflow do GitHub Actions para instalar API 37 e usar Gradle 9.3.1.
- Removido o bloco `kotlinOptions` legado; o alvo JVM acompanha `compileOptions` no Kotlin integrado.

## Código e estabilidade

- Corrigida a inferência de tipo do `spring` de `IntOffset` no painel de volume e substituído o threshold indisponível por `IntOffset(1, 1)`.
- Substituída a referência problemática ao broadcast de estado do SIM pela action string documentada.
- Protegidas leituras de estado da telefonia contra ausência/revogação de `READ_PHONE_STATE`.
- O monitor agora registra/desregistra o `TelephonyCallback` quando a permissão muda, sem exigir reiniciar o serviço.
- Adicionada a solicitação de `BLUETOOTH_CONNECT` na tela de permissões.
- Adicionada a permissão normal `MODIFY_AUDIO_SETTINGS` usada pelo painel de volume.
- Ajustado o início dos serviços em primeiro plano: o tipo `specialUse` é informado apenas no Android 14 ou superior.
- Tratadas falhas ao adicionar as janelas overlay para evitar que uma recusa do sistema encerre o processo com uma exceção não tratada.

## Verificações realizadas

- XML do projeto: parse validado.
- YAML do GitHub Actions: parse validado.
- Fontes Kotlin: análise sintática sem erros de parser.

## Limitação da validação

Não foi possível executar `:app:assembleDebug` neste ambiente: não há Gradle/Android SDK instalado e a rede está indisponível para baixar as dependências. A compilação completa ainda precisa ser confirmada pelo GitHub Actions. Erros de API/dependência ou incompatibilidades que só aparecem com o classpath Android/Compose podem surgir nessa etapa.
