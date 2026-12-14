# 設定による検索欄追加の検証（2026-12-14）

Minecraft 1.20.1、Forge 47.4.10、Java 17、Windows、日本語表示。製品は 1.0.8-zenzai.5。隔離したシングルプレイ環境で再マッピング済み JAR と専用検証 MOD を使用。普段のプロファイルは使用していない。

## 自動テスト

Gradle の build と JUnit 106 件が成功。失敗、エラー、スキップは 0 件。設定解析、重複、MOD 不在、フィールド型、専用処理の優先順位、欄の交換後の遅延結果破棄、対象メニューの限定、検索欄の切り替え、非同期結果の破棄、キー、学習、設定、変換、実モデル試験を含む。

## 検証用 MOD での設定追加試験

meltypeprobe 1 の Catalog は通常の Screen で、Filter と Notes というラベルの EditBox を保持する。既存の検索欄自動検出には該当しない。日本語の 3 項目を検索する処理は query の変更通知に接続した。製品コードにはこの画面名やフィールド名を追加していない。

```text
meltypeprobe,meltype.probe.SearchProbe$Catalog,query
```

同一の隔離プロファイル、同一の製品と検証 MOD で 2 回起動した。Google 無効、モデルなしの辞書変換。設定ファイルなしでは tetsu が英字のまま入った。上記ルールを追加して再起動すると「古インゴット」の「古」を選択して tetsu → Space → 1 で「鉄インゴット」に置換でき、検索 0 → 1 件、変更通知 1 回。Enter で「前古後」→「前鉄後」も通知 1 回。文脈「前」、Esc 取消、メモ欄 abc への切替と候補破棄、非表示・読み取り専用の除外、画面終了時の破棄を確認した。

同時に不正な 6 行を混在させ、重複、クラス不明、MOD 不在、項目不足、型違い、フィールド不明の診断が各 1 回だけ記録された。再現には下記 missing の手順で設定なし、次に証跡 ZIP の base/search-fields.txt を config/meltype/ に置いた状態で起動する。

## 実在 MOD の既存専用処理の回帰試験

以下は既存の専用処理で動く MOD。設定だけで新たに対応した実在 MOD は今回未検証。競合確認用に ae2,appeng.client.gui.me.common.MEStorageScreen,searchField も登録した。通常は登録不要。

AE2 Forge 15.4.11、GuideME 20.1.7。検証 MOD が統合サーバーに電源、ケーブル、ドライブと 1k セルを設置し、無線アクセスポイントを追加。設置型はパーツから開き、無線 2 種は充電してアクセスポイントにリンクしたアイテムをプレイヤーのインベントリから開いた。実画面のクリック処理と Minecraft の KeyboardHandler に入力を送り、欄の値、カーソル、候補、AE2 の Repo、EMI の検索結果を照合した。ログの番号と実際に開いたメニュー ID を次の表に示す。各画面を検査する前にメニュー ID の一致を確認した。Google CGI は無効。

| 番号 | 端末 | メニュー ID | 確定キー |
|---|---|---|---|
| 1 | ME | ae2:item_terminal | 1 |
| 2 | ME クラフト | ae2:craftingterm | Enter |
| 3 | パターンエンコード | ae2:patternterm | 1 |
| 4 | ワイヤレス | ae2:wirelessterm | Enter |
| 5 | ワイヤレスクラフト | ae2:wirelesscraftingterm | 1 |

### EMI 1.1.24+1.20.1 Forge 併用

Zenzai v3.5-xsmall Q8_0 を CPU 2 スレッドで使用。AE2 の外部検索同期は ON。5 画面とも次の確認に合格した。

- 鉄インゴット、金インゴット、石の 3 種から「古インゴット」で 0 件。「古」を選択して tetsu → Space で候補を出し、上表のキーで確定。右側を残して「鉄インゴット」となり、カーソルは「鉄」の直後。検索結果は鉄インゴット 1 件。EMI の stone は維持。
- AE2 を空にして未確定のまま EMI へ移動。未確定入力と候補が消え、EMI は「鉄」の確定で 2,201 件から鉄インゴットを含む 25 件に絞り込まれた。AE2 は空欄で 3 種を維持。
- EMI から未確定のまま戻った場合も候補が消え、AE2 の「インゴット」の先頭へ「鉄」を挿入できた。EMI は「鉄」のまま。

### AE2 と EMI なし

モデルなし、Zenzai 有効で起動し、辞書への切り替えを確認した。任意の Mixin が対象クラス MEStorageScreen を発見できない警告を出すが、起動とワールド参加に成功。Chat、Anvil、Sign、Book の各画面を検証 MOD から開き、既存文字列への「鉄」の途中挿入、画面終了時の破棄、チャットのスラッシュ除外、直接入力、F6〜F10、標準検索欄の切替と選択置換に合格した。金床での実際の改名、看板や本の保存は試験していない。

## 再現

JDK 17 で製品をビルドする。実モデルの JUnit 試験には MELTYPE_ZENZAI_TEST_ROOT に検証用 meltypemc ディレクトリを指定する。専用検証 MOD も作る場合は、次のコマンドのパスに ForgeGradle で Mojang official 1.20.1 名に変換した AE2 15.4.11 を指定する。

```powershell
./gradlew.bat -Pprobe "-Pae2ProbeJar=C:/test/ae2-mapped.jar" probeJar build
```

検証専用の空のゲームディレクトリに製品と検証 MOD、配布版 AE2 と GuideME を置く。日本語にし、初回設定を済ませ、Google CGI と学習を無効にする。JVM 引数に `-Dmeltype.single=true` を追加し、EMI と実モデルを導入して Zenzai を有効にした場合は `-Dmeltype.probe=ae2emi`、EMI なしの場合は `-Dmeltype.probe=ae2` を指定する。検証 MOD は TerminalTest ワールドを作成または再利用し、ブロック設置と入力、終了を自動実行する。通常の環境には入れない。

AE2 と EMI のない試験では、製品と検証 MOD だけを別のゲームディレクトリに置く。Google CGI を無効、Zenzai を有効にしてモデルを置かず、`-Dmeltype.single=true -Dmeltype.probe=missing` を指定する。こちらは SearchTest ワールドを使う。

## 未確認

物理キーボードやマウスでの手動操作、候補の見た目、専用サーバー接続、外部検索専用モード、他の端末や他バージョン、JEI、REI、Google 実通信は今回の隔離試験の対象外。AE2 の内部フィールドと同期処理に依存するため、別バージョンでは再検証が必要。
