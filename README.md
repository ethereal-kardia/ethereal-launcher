# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし。

## 特徴（現状）

- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付
- アプリグリッド（4列・ラベル日本語ソート）
- 検索バー / ヘッダー上スワイプ / 右下のドロワーボタン（■4点アイコン）でドロワーを開く。ドロワーは検索欄オートフォーカス＋ラベル部分一致フィルタ
- アイコン長押しで「アプリ情報」「アンインストール」「ホームに追加/外す」「フォルダへ移動」「非表示にする」
- 初期ホームは空。ドロワーでアプリを長押し→「ホームに追加」で使うアプリだけを配置
- ホーム/ドロワーともにアプリのフォルダ分けに対応（フォルダ内のアプリを起動・編集・リネーム・削除）
- ドロワー上部に「最近使ったアプリ」横スクロール行（最大12件、起動のたびに更新）
- ドロワー下部「レイアウト編集」ボタンで選択モードに入り、複数アプリを選んでフォルダ作成
- 非表示アプリ: ドロワー下部「非表示のアプリ (N)」から全アプリをチェックボックスで選択（検索付き）・「すべて戻す」
- AppWidgetHost によるウィジェット表示（ホーム上部に縦積み、プレビュー付きピッカー、右下ハンドルでサイズ変更、×で削除）
- ウィジェット左右の余白を設定ダイアログで 0/8/16/24dp から選択
- ホームで2本指ピンチ→メニュー→設定画面
- 時計・検索バーは長押しで非表示（設定の「時計を表示」「検索バーを表示」で復帰）
- ウィジェットもホームのグリッドマス上に自由配置：左上ハンドルで移動、右下ハンドルでマス単位数のリサイズ（重なりは拒否して元位置へ）。アプリ/フォルダはウィジェットの無いマスへ自動整列
- ホームのアイコン/フォルダも長押しでつかんでグリッド自由移動（長押しだけならアプリメニュー/フォルダを開く。重なりは元位置へ）。位置はアプリ/フォルダごとに永続化
- アプリ名表示はホームとドロワーで別々に設定可能
- ウィジェットピッカーはアプリごとの見出し付きでグループ化
- アイコンの大きさは5段階（小/中/大/特大/最大 36〜72dp）、ホーム列数2〜10・行数3〜12・ドロワー列数2〜10を設定の＋/−で増減可能
- 自動アップデート: 起動時に GitHub Releases を確認し、新バージョンがあればホーム上部に通知 → 「更新」でダウンロード→インストーラ起動（×で閉じたバージョンは再表示しない）
- HOMEボタン再押下でドロワー/検索/ダイアログをリセット（Backキーは開いているレイヤーを閉じる）
- 設定ダイアログ（ドロワー下部「設定」）: ホーム列数・行数・ドロワー列数を＋/−で増減、時計/検索バー/アプリ名の表示ON/OFF、アイコンの大きさ5段階、ウィジェットの余白
- ホームの空き領域を長押しでメニュー（設定 / ウィジェットを追加 / ホームにフォルダを作成 / 非表示のアプリを選択）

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
