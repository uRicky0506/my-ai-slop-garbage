# Zenzai 関連の第三者表記

MeltypeMC のソースには既存の [GPL-3.0](LICENSE) が適用される。以下のモデルと推論サーバーは別ファイルで、Mod JAR に含めない。自動ダウンロードは行わない。

## Miwa-Keita

- [zenz-v3.5-xsmall-gguf](https://huggingface.co/Miwa-Keita/zenz-v3.5-xsmall-gguf/tree/3f1dd14ab8e172e9be09ed02b9772678b9b5705a) の [ggml-model-Q8_0.gguf](https://huggingface.co/Miwa-Keita/zenz-v3.5-xsmall-gguf/resolve/3f1dd14ab8e172e9be09ed02b9772678b9b5705a/ggml-model-Q8_0.gguf)。58,415,808 bytes、SHA-256 `47267b1158ef284d6b1229afd96c66ac6e1c520c41f73219792c49c9381df64b`。ファイル名だけ変更し、内容は未変更。
- [zenz-v3.2-xsmall](https://huggingface.co/Miwa-Keita/zenz-v3.2-xsmall/tree/a5985b590c984e71d7d6088551aaec557508d4d2) の [model.safetensors](https://huggingface.co/Miwa-Keita/zenz-v3.2-xsmall/resolve/a5985b590c984e71d7d6088551aaec557508d4d2/model.safetensors)。45,030,848 bytes、SHA-256 `bb4ac2c9ee3bfd29ff3d1fdff805679f52699ab6d5829b67c7a3f6ff827ff56a`。比較用に GPT-2 の前処理を指定して GGUF Q8_0 に量子化。生成物の SHA-256 `48be31e9e7e58fd8a59d25637563535eda90c675cf10615b044540a43a05db6e`。
- 両モデルとも作者は Miwa-Keita。ライセンスは [Creative Commons 表示–継承 4.0 国際](https://creativecommons.org/licenses/by-sa/4.0/deed.ja)。v3.2 の量子化版も同じ条件で提供する。再配布時は作者、出典、変更内容、ライセンスを表示し、翻案を共有する場合は継承条件に従う。作者による推奨を意味しない。

## 推論サーバー・実装資料

- v3.5 は [azooKey/llama.cpp 1d50055](https://github.com/azooKey/llama.cpp/tree/1d50055985c521dde0d784f042b8fbc5fcd6958e) の [MIT License](https://github.com/azooKey/llama.cpp/blob/1d50055985c521dde0d784f042b8fbc5fcd6958e/LICENSE)。v3.2 の比較は [ggml-org/llama.cpp b11719](https://github.com/ggml-org/llama.cpp/releases/tag/b11719)（MIT）。Windows Vulkan x64 zip の SHA-256 は `08dde7f4133443ac629431c35f0435e267ca73251fc002cb95e10625424e2963`。
- [Meltype](https://github.com/yksr-melt/Meltype/tree/4e730e4186ad11d31acdd33eadc9dfcaff7fe3e6) の変換器と [AzooKeyKanaKanjiConverter](https://github.com/azooKey/AzooKeyKanaKanjiConverter/tree/6da817432df43103904332a237a424a1ff015d14) のプロンプト構築・テストを参照し、Kotlin で実装した。

## Kotlin 標準ライブラリ

Kotlin stdlib 2.4.20, Copyright JetBrains s.r.o. and Kotlin contributors.
[Apache License 2.0](KOTLIN-LICENSE.txt)。Forge 版はパッケージを net.oyasai.meltype.internal.kotlin 以下に移して同梱。元のソースは https://github.com/JetBrains/kotlin を参照。
