# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし。

## 特徴（現状）

- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付（長押しで非表示可）
- ホームはページ式（最大5ページ、余白/アイコン長押しドラッグで端に持っていくと自動でページ追加。メニューで最後のページを削除可）
- ホームのアイコン/フォルダは長押しでつかんでグリッドへ自由移動、位置はアプリ/フォルダごとに縦横別で永続化
- ホームのアイコンを別のアイコンに重ねてドロップ→フォルダ作成、フォルダに重ねてドロップ→そのフォルダへ追加
- ホームのアイコンをドックへドラッグして追加（ドックはハイライト表示）。ドックからは外へドラッグしてホームの指を離した位置に着地、ドック内は長押しドラッグで並び替え
- ゴミ箱へドラッグでホームから削除
- ドロワー: 右下ボタン / 検索バー / ヘッダー上スワイプ / 2本指上スワイプ / ダブルタップで開く。スワイプ系は設定「スワイプでドロワーを開く」でOFFにできる
- ドロワーは検索欄フィルタ（正規化で日本語⇄ローマ字/カナ差を吸収）、最近使ったアプリ行（最大12件）、名前順（五十音）ソート設定、長押しドラッグ並び替え、レイアウト編集（複数選択→フォルダ作成/非表示）
- フォルダ: 開いた画面で長押しドラッグ並び替え、編集・リネーム・削除。ドロワー/ホームで別管理
- アイコン長押しで「アプリ情報」「アンインストール」「ホームに追加/外す」「フォルダへ移動」「非表示にする」、ショートカット一覧
- 非表示アプリ管理: アプリの無効化/有効化、一括無効化、一括アンインストール (su)
- AppWidgetHost によるウィジェット表示（ピッカーはアプリごとにグループ化、プレビュー付き）
- ウィジェットは長押しドラッグで指に自由追従→サブグリッドへスナップ、8方向ハンドルでリサイズ、重なりは相手を押しのけるか元位置へ戻す。ロック/削除/元に戻す対応
- ホームの余白ダブルタップで画面オフ（アクセシビリティ許可が必要）、余白長押しでホームメニュー（設定 / ウィジェットを追加 / ホームにフォルダを作成 / 非表示のアプリ / ページ追加・削除）
- ホームで2本指ピンチイン→メニュー、ピンチでアイコン一時縮小プレビュー
- 設定: ホーム列数/行数（縦横別）・ドロワー列数、時計/検索バー/アプリ名（ホーム・ドロワー別）の表示、アイコンの大きさ5段階、ウィジェット余白、スワイプでドロワー、ドロワーを名前順、ダブルタップで画面オフ
- バックアップ/復元（SAF、JSON。ウィジェット配置と最近使ったアプリは除外）
- 自動アップデート: 起動時に GitHub Releases を確認し、新バージョンがあればホーム上部に通知 → 「更新」でダウンロード→インストーラ起動
- HOMEボタン再押下でドロワー/検索/ダイアログをリセット（Backキーは開いているレイヤーを閉じる）

## 権限

| 権限 | 用途 |
|---|---|
| INTERNET | GitHub Releases API の更新チェックと APK ダウンロードのみ |
| REQUEST_INSTALL_PACKAGES | ダウンロードした更新APKのインストール |
| BIND_APPWIDGET | ウィジェットホスト（AppWidgetHost） |

広告SDK・解析SDK・位置情報・連絡先などへのアクセスは無し。
- `AndroidManifest.xml` の `<queries>` に MAIN/LAUNCHER を宣言（Android 11+で端末内の全ランチャーアプリを列挙するため）

## 構成

- `app/src/main/java/jp/kirin/ethereal/MainActivity.kt` — Activity、ライフサイクル、WidgetHostManagerの所有
- `app/src/main/java/jp/kirin/ethereal/LauncherUi.kt` — Compose UI（Home / Drawer / LauncherGrid / AppCell / FolderCell / AppDialog / ウィジェット領域・リサイズ）
- `app/src/main/java/jp/kirin/ethereal/DialogComponents.kt` — 汎用ダイアログ（テキスト入力、アプリ複数選択、フォルダ管理、非表示アプリ選択）
- `app/src/main/java/jp/kirin/ethereal/Folders.kt` — フォルダ永続化（ドロワー/ホームのscope別）
- `app/src/main/java/jp/kirin/ethereal/WidgetPreview.kt` — ウィジェット提供元のプレビュー生成
- `app/src/main/java/jp/kirin/ethereal/AppRepository.kt` — ランチャー対象アプリの列挙・起動・アプリ情報・アンインストール
- `app/src/main/java/jp/kirin/ethereal/WidgetHostManager.kt` — AppWidgetHost ラッパー（割当・bind・設定・ビュー生成・サイズ永続化）
- `app/src/main/java/jp/kirin/ethereal/SettingsStore.kt` / `SettingsDialog.kt` — 設定の永続化（列数・時計/ラベル表示・アイコンサイズ・ウィジェット余白・更新通知の既読）と設定ダイアログ
- `app/src/main/java/jp/kirin/ethereal/HomeMenu.kt` — ホーム長押しメニュー

## ビルド

JDK/Android SDK は不要。Docker の `ghcr.io/cirruslabs/android-sdk:36` に gradle 8.11.1 をマウントして使う。`keystore.properties` と `.keystore/ethereal.jks` がプロジェクト直下にある場合、debug/release とも同じ鍵で署名する（両方 `.gitignore` 済み）。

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

- 配布APKは release 署名 + R8/リソース圧縮（v0.10.0〜）。APKは約2MB
- v0.9.0以前は毎回異なる debug 鍵で署名されていたため、v0.10.0 は上書きインストール不可（一度アンインストールが必要）。v0.10.0 以降は固定鍵なので上書き更新できる
- ウィジェットは縦積み。右下ハンドルで幅・高さを変更、余白は設定から（自由な座標配置は未対応）
- MIUI でサードパーティランチャーを既定にすると、タスクキューの長押しメニューが効かなくなる（OS側の既知挙動）
