# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし・ネットワーク権限なし。

## 特徴（現状）

- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付
- アプリグリッド（4列・ラベル日本語ソート）
- 検索バー / ヘッダー上スワイプでドロワーを開く。ドロワーは検索欄オートフォーカス＋ラベル部分一致フィルタ
- アイコン長押しで「アプリ情報」「アンインストール」
- AppWidgetHost によるウィジェット表示（ホーム上部に縦積み、「＋ ウィジェットを追加」で自前ピッカー、右上×で削除）
- HOMEボタン再押下でドロワー/検索/ダイアログをリセット

## 構成

- `app/src/main/java/jp/kirin/ethereal/MainActivity.kt` — Activity、ライフサイクル、WidgetHostManagerの所有
- `app/src/main/java/jp/kirin/ethereal/LauncherUi.kt` — Compose UI（Home / Drawer / AppGrid / AppCell / AppDialog / ウィジェット領域）
- `app/src/main/java/jp/kirin/ethereal/AppRepository.kt` — ランチャー対象アプリの列挙・起動・アプリ情報・アンインストール
- `app/src/main/java/jp/kirin/ethereal/WidgetHostManager.kt` — AppWidgetHost ラッパー（割当・bind・設定・ビュー生成・永続化）

## ビルド

JDK/Android SDK は不要。Docker の `ghcr.io/cirruslabs/android-sdk:36` に gradle 8.11.1 をマウントして使う。

```bash
# 初回: gradle 8.11.1 を ~/.cache/gradle-dist へ取得
mkdir -p ~/.cache/gradle-dist && cd ~/.cache/gradle-dist
curl -sSL -o gradle-8.11.1-bin.zip https://services.gradle.org/distributions/gradle-8.11.1-bin.zip
unzip -q gradle-8.11.1-bin.zip

cd /path/to/ethereal
docker run --rm -v "$PWD":/proj \
  -v ~/.cache/gradle-dist:/gdist -v ~/.gradle-android:/root/.gradle -w /proj \
  ghcr.io/cirruslabs/android-sdk:36 \
  /gdist/gradle-8.11.1/bin/gradle :app:assembleDebug --console=plain
# 出力: app/build/outputs/apk/debug/app-debug.apk
```

## 実機インストール

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 既定ランチャー設定後、ウィジェットのbindが弾かれる環境（MIUI等）では:
adb shell appwidget grantbind --package jp.kirin.ethereal --user 0
```

## 既知の制約

- 署名は debug のみ（release 署名・R8 未設定）
- ウィジェットは固定高さ・縦積みでリサイズ不可
- MIUI でサードパーティランチャーを既定にすると、タスクキューの長押しメニューが効かなくなる（OS側の既知挙動）
- アイコンは初期案のまま（燕モチーフ）
