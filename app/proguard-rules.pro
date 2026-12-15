# R8/ProGuard 追加ルール（Compose / material3 の消費ルールは依存側に同梱されている）
# クラッシュスタックの行番号を残す
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
