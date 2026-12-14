# Meltype MC Zenzai 版（Forge 1.20.1）

## 導入

1. Windows x64 に Minecraft Java Edition 1.20.1 と Forge 47.4.10、Java 17 を用意します。Forge の対応範囲は 47.4.10 以上 48 未満で、検証版は 47.4.10 です。
2. 対象インスタンスの mods に `meltypemc-forge-1.20.1-1.0.8-zenzai.5.jar` だけを追加します。サーバーへの導入、Fabric API、Kotlin for Forge は不要です。Kotlin 標準ライブラリは他の MOD と衝突しないよう名前を変更して同梱しました。
3. ローカル AI も使う場合は前回の MeltypeMC-Zenzai-Windows-x64.zip の **meltypemc フォルダーだけ**をゲームディレクトリに配置します。同 ZIP の mods は Fabric 版なので使用しません。

```text
ゲームディレクトリ/
  mods/meltypemc-forge-1.20.1-1.0.8-zenzai.5.jar
  meltypemc/models/zenz-v3.5-xsmall-Q8_0.gguf
  meltypemc/v3.5/llama-server.exe
  config/meltype/config.properties
  config/meltype/learned_words.txt
```

設定と学習ファイルは保存時に作成されます。Zenzai の初期値は OFF、Google CGI は ON です。**完全ローカルで使う場合は文字を入力する前に** チャットを開き F12 → Google変換「送信しない」→「Zenzai 設定…」→ ON →「保存して戻る」→「完了 / 保存して戻る」と操作します。設定は入力欄のモード表示を右クリックしても開けます。設定を開く前に編集中の入力を確定してください。

AUTO は v3.5 のモデルと実行ファイルが揃っていれば CPU 2 スレッドで起動します。v3.5 は azooKey/llama.cpp の 1d50055985c521dde0d784f042b8fbc5fcd6958e 専用です。この版では Vulkan の ENGRAM_GATHER が未対応のため、Vulkan 指定時も v3.5 は CPU を使います。待機中や失敗時は Google CGI が有効なら読みを送信し、無効時や通信失敗時はローカル辞書を使います。プロンプトの文脈は Google に渡しません。配置を直した後は「再接続」を押してください。

Windows の IME は半角英数で使います。Ctrl+Space で直接入力を切り替え、Space で候補を表示し、数字または Enter で確定します。F6〜F10 は順にひらがな、全角カナ、半角カナ、全角英数、半角英数です。チャット先頭の / でコマンド入力に移ります。

## 検索欄での使い方

EMI は任意です。[EMI 1.1.24+1.20.1 Forge](https://modrinth.com/mod/emi/version/Axuu9I9R) を併用する場合は同じ mods に追加します。旧版の MeltypeMC との同時導入は避けてください。

- 日本語名で検索するには Minecraft の言語を日本語にします。検索欄をクリックし、日本語モードで tetsu → Space → 1 と入力すると、先頭候補の「鉄」が入ります。確定までは検索語を変更しません。
- 変換中に Enter で確定、Esc で変換を取り消します。変換していないときは EMI 本来の Enter と Esc が使えます。
- @minecraft や #、正規表現などの連続入力には Ctrl+Space で直接入力に切り替えてください。モード切替キーと設定キーは Meltype が使います。
- フォーカスを移すと未確定の入力は破棄されます。検索語も通常の変換と同様に学習対象になり、Google が有効ならフォールバック時に読みが外部に送信されます。

## AE2 の検索欄

次の 5 端末の在庫検索に対応しています。

- ME ターミナル
- ME クラフトターミナル
- ワイヤレスターミナル
- ワイヤレスクラフトターミナル
- パターンエンコードターミナル

無線の 2 端末は充電して ME ワイヤレスアクセスポイントにリンクし、通信範囲内で開きます。パターンエンコードターミナルでは上部の在庫を検索します。

旧版の MeltypeMC は外し、上記 JAR だけをクライアントに入れます。AE2 を使う場合は Applied Energistics 2 Forge 15.4.11 と、その必須依存 GuideME 20.1.7 を用意してください。EMI 1.1.24+1.20.1 Forge は任意です。MeltypeMC の JAR にこれらの MOD は含まれません。

- 両方の検索欄を使う場合、AE2 側は「外部検索を使用」（useExternalSearch）を OFF にします。既定は OFF です。ON では従来どおり AE2 の欄が隠れ、外部検索が絞り込みを担当します。
- 日本語表示で ME の検索欄をクリックし、tetsu → Space → 1 または Enter で「鉄」を確定すると、在庫が絞り込まれます。選択した範囲の置換や途中挿入もできます。
- EMI と併用中にこの 5 画面を開いている間は、それぞれの検索語を独立させます。AE2 の syncWithExternalSearch が ON でもコピーを抑え、設定値は書き換えません。未確定のまま別の欄へ移ると、変換中の文字と候補は破棄されます。
- 他の AE2 端末、JEI、REI はこの独立化の対象外です。

## 設定から検索欄を追加する

ゲームを終了し、ゲームディレクトリの `config/meltype/search-fields.txt` を UTF-8 で作成します。自動生成はしません。反映にはクライアントを再起動します。不要な行は削除するか、先頭に # を付けてください。

```text
# modId,screenClass,field
meltypeprobe,meltype.probe.SearchProbe$Catalog,query
```

この例は同梱ソースからビルドした検証専用 MOD 用です。通常環境には登録不要です。実際の MOD では次の 3 項目を配布版の名前に置き換えます。

| 項目 | 指定する値 |
|---|---|
| modId | Forge の MOD ID。表示名ではありません |
| screenClass | 実際に開く Screen の完全修飾クラス名。内部クラスは $ で区切ります |
| field | そのクラス自身が宣言したインスタンスフィールド名。private 可。宣言型が EditBox または派生型のもの |

名前は MOD のソースや配布版で確認します。大文字小文字を区別します。複数欄は 1 行ずつ指定します。空行とコメントは無視し、同じ画面とフィールドの重複は最初の有効な登録を使います。継承元のフィールド、static、入れ子のパス、ワイルドカードは使えません。MOD ID はロード有無の判定に使います。

EMI・AE2 専用処理、設定の記載順、追加アダプター、一般検出の順に判定します。一般検出の対象を設定で除外する機能はありません。表示中で有効、編集可能、フォーカス中の欄だけが対象です。確定には EditBox の insertText を使用します。検索以外の個人情報や認証の欄を指定しないでください。Google CGI 有効時は読みが外部へ送信される場合があります。

最初の入力先探索で設定と画面クラスを読み、指定画面で必要になったフィールドだけを解決します。失敗も含めてキャッシュします。問題のある行はスキップします。logs/latest.log で search-fields.txt を検索すると行番号、指定内容、理由が分かります。mod not loaded は MOD 不在、screen class unavailable は画面クラスを解決できない状態、NoSuchFieldException は指定フィールドなし、wrong type は型違い、duplicate は重複です。先に専用処理が入力先を返す場合、設定のフィールド判定には進みません。

独自ウィジェットや確定後に別の検索更新処理が必要な場合は SearchAdapter を実装します。Forge イベントより先にキーを消費する MOD には専用統合が必要です。

## アダプターの追加

画面のフォーカス経路を最大 10 段たどります。コンテナ画面内の入力可能な EditBox、その他の画面でラベルが Search・検索を含む欄、クラス名に Search を含む EditBox は自動判定します。認証欄などに誤って介入しないよう、その他の画面で無名の欄を一律には拾いません。

独自ウィジェットにはクライアント初期化時に一度、メインスレッドで SearchInputs.register を呼びます。以下は Java での実装例です。独自 MOD 側のメソッド名に読み替えてください。

```java
SearchInputs.register(screen -> {
    if (!(screen instanceof MyScreen view)) return null;
    var field = view.searchField();
    if (!field.isVisible() || !field.isEditable() || !field.isFocused()) return null;
    int start = Math.min(field.cursor(), field.selectionAnchor());
    return ScreenInput.custom(field, field.text(), start, text -> {
        field.replaceSelection(text);
        view.refreshResults();
    });
});
```

同じ欄には毎回同じ owner を渡します。start は UTF-16 の選択開始位置です。確定時には右側を保持して選択を置換し、検索更新が自動で起きるなら手動更新は省きます。標準 EditBox なら ScreenInput.Companion.box(field) を返すだけです。登録順で最初に見つかった欄を採用します。別 MOD が Forge のイベント前に入力を消費する場合は、その MOD の経路を確認する必要があります。

## 開発

JDK 17 を JAVA_HOME に設定し、PowerShell で次のコマンドを実行します。Gradle 8.8、ForgeGradle 6.0.54、Mojang official 1.20.1、Kotlin/JVM 2.4.20（ターゲット 17）を使用します。

- `./gradlew.bat clean build` でテストと再マッピングを行います。配布物は build/libs 以下です。
- `./gradlew.bat runClient` で開発クライアントを起動します。
- 実モデルテストを行う場合だけ、環境変数 MELTYPE_ZENZAI_TEST_ROOT に検証用の meltypemc ディレクトリの絶対パスを指定します。未指定時は実モデルのテストをスキップします。
- 専用の検証 MOD は [検証結果](VALIDATION.md) を参照してください。通常の導入には使いません。

ライセンスは [GPL-3.0](LICENSE) です。モデル・ネイティブ実行ファイルは別配布です。[帰属表示](THIRD_PARTY_NOTICES.md)も参照してください。


## AI 利用と検証状況

本作品の移植、Zenzai・検索欄対応、検証コードの作成には AI を使用しました。検証結果と未確認事項は VALIDATION.md を参照してください。物理操作と専用サーバー接続は今回未確認です。
