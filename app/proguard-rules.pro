# R8/ProGuard 追加ルール（Compose / material3 の消費ルールは依存側に同梱されている）
# オープンソースアプリのため難読化を無効化し、不要コード削除(Shrinking)のみ行う（Play プロテクト誤検知対策）
-dontobfuscate
# クラッシュスタックの元のソースファイル名と行番号を残す
-keepattributes SourceFile,LineNumberTable
