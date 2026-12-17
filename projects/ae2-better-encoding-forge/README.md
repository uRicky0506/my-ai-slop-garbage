# AE2 Better Encoding — Forge 1.20.1

AE2 のパターンエンコード端末に「副産物をリクエスト可能にする」切り替えを追加する、[AE2 Better Encoding 1.1.0](https://www.curseforge.com/minecraft/mc-mods/ae2-better-encoding/files/9891263) の非公式 Forge 移植です。加工パターンをエンコードすると設定が保存され、主産物と副産物を AE2 の自動クラフトで個別に要求できます。

## ビルドとテスト

JDK 17 を用意し、このディレクトリで Gradle Wrapper を実行します。初回は Gradle と依存関係の取得にインターネット接続が必要です。

| 目的 | Windows PowerShell | Linux / macOS |
| --- | --- | --- |
| 配布用 JAR をビルド | `.\gradlew.bat build` | `./gradlew build` |
| 専用サーバーの GameTest を実行 | `.\gradlew.bat runGameTestServer` | `./gradlew runGameTestServer` |

生成された JAR は `build/libs/ae2-better-encoding-1.1.0-forge-1.20.1.jar` にあります。

## 導入と使い方

Minecraft 1.20.1 と Forge 47.4.10 の環境で、本 MOD と [AE2 15.4.11](https://www.curseforge.com/minecraft/mc-mods/applied-energistics-2/files/8991271)、[GuideME 20.1.7](https://www.curseforge.com/minecraft/mc-mods/guideme/files/6489464) をクライアントと専用サーバーの `mods` フォルダーに入れます。パターンエンコード端末を加工モードに切り替え、副産物の要求を有効にしてからパターンをエンコードしてください。

## 検証と既知の問題

- シングルプレイでボタン操作、設定の保存、ワールド再起動後の保持を確認しました。
- 専用 GameTest サーバーで、副産物4個の要求が加工2回で完了し、原料の消費数と両出力の個数が合うことを確認しました。
- WCWT 1.20.1.11 と Pattern Encoding Access Terminal（PEAT）1.0.4 は、専用 GameTest サーバーで連携の読み込みを確認しました。任意端末の画面操作は未検証です。PEAT の同梱版 AE2AddonLib 1.0.2 では専用サーバーの起動に失敗したため、検証時は [AE2AddonLib 1.0.4](https://www.curseforge.com/minecraft/mc-mods/ae2addonlib/files/7668681) を追加しました。

## AI 利用とライセンス

移植コードとテストの作成に AI を使用しました。移植元は Ice_k875 作の [AE2 Better Encoding](https://www.curseforge.com/minecraft/mc-mods/ae2-better-encoding)（MIT）です。ボタン画像と翻訳を移植元から引き継いでいます。[MIT ライセンスと著作権表示](LICENSE)を参照してください。

Gradle Wrapper は [Gradle 8.8](https://github.com/gradle/gradle/tree/v8.8.0)（Apache License 2.0）です。Forge、AE2、GuideME などの依存関係はビルド時に各配布元から取得します。
