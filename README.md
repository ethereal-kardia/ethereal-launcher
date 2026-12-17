# Ethereal Launcher

自作のAndroid用ホームアプリ（ランチャー）。Kotlin + Jetpack Compose 製、広告なし・テレメトリなし。現在 v0.64.x。

## 特徴（現状）

### ホーム
- 壁紙を透かす透過ホーム。上部に時計（HH:mm / 40sp）と日付（長押しで非表示可）、検索バー
- **ページ式ホーム**: 横に最大5ページ。各ページはサブグリッド（4分割／セル）単位で管理
  - ページ端までアイコン/ウィジェットをドラッグすると自動でページ送り（1ドラッグ1ページ）。最終ページの端では新しいページを自動作成
  - ページインジケータ（ドット）: タップでそのページへ移動
  - ホームメニューからページ追加・最後のページを削除
- **縦横別レイアウト**: ホームの列数・行数、アイコン/ウィジェット配置は縦画面と横画面で別々に保存
- ホームのアイコン/フォルダは長押しでつかんで指に自由追従、離した位置のグリッドへスナップ、位置はアプリ/フォルダごとに縦横別で永続化。ドロップ先が埋まっていれば同じページの一番近い空きマスへ
- ホームのアイコンを別のアイコンに重ねてドロップ→フォルダ作成、フォルダに重ねてドロップ→そのフォルダへ追加
- ゴミ箱へドラッグでホームから削除（6秒以内なら Undo で元の位置に復元）
- 余白ダブルタップで画面オフ（アクセシビリティサービス `ScreenLockService` の許可が必要）
- 余白長押しでホームメニュー（設定 / ウィジェットを追加 / ホームにフォルダを作成 / ドックのアプリを選択 / 非表示のアプリを選択 / ページ追加・削除 / アイコン配置を自動整列に戻す）
- ホーム上の2本指スワイプ: 下で通知シェード、上でドロワー
- ホームでピンチイン→メニュー（ウィジェット配置のオーバービュー付き、ページのサムネイルをタップで移動）、ピンチアウトでメニューを閉じる

### ドック
- ホームの四辺に置けるドック（縦画面/横画面で位置を個別設定: 下・上・左・右）
- 段数 1〜4、太さは自動または 56〜420dp（ドックの余白を長押しドラッグで太さ変更）
- ホームからアイコンをドックへドラッグして追加（ホバーでハイライト）。ドックから外へドラッグするとホームの離した位置へ着地
- ドック内は長押しドラッグで並び替え
- スクロール追従（固定／ドックごと追従）を設定で切替

### ドロワー
- 右下ボタン / 検索バー / ヘッダー上スワイプ / 2本指上スワイプ / ダブルタップで開く（スワイプ系は設定「スワイプでドロワーを開く」でOFF可）。指に追従するインタラクティブ開き
- 検索欄フィルタ: NFKC正規化＋小文字化＋カタカナ→ひらがなで一致（「かめら」で「カメラ」、「ｇｏｏｇｌｅ」で「Google」）。空白区切りAND、前方一致→単語境界→部分一致の順に並べ替え。フォルダ名も対象
- 最近使ったアプリ行（最大12件、設定で表示切替）
- 名前順（五十音）ソート設定。右端に五十音の名前順インデックス（数字・その他は「#/他」）。※漢字で始まるアプリは「他」に入る
- 長押しドラッグで並び替え、レイアウト編集（複数選択→フォルダ作成/非表示）
- **ドロワーのアプリを長押し→そのままホームへドラッグ**して配置（指に追従するゴースト、離した位置に着地、ドロワーは閉じる）

### フォルダ / アプリ管理
- フォルダ: 開いた画面で長押しドラッグ並び替え、編集・リネーム・削除。ドロワー/ホームで別管理
- アイコン長押しで「アプリ情報」「アンインストール」「ホームに追加/外す」「フォルダへ移動」「非表示にする」、ショートカット一覧
- 非表示アプリ管理: 通常アプリの非表示、アプリの無効化/有効化・一括無効化、一括アンインストール（su / Magisk が必要）

### ウィジェット
- AppWidgetHost によるウィジェット表示。ピッカーは同名アプリのパッケージを1グループにまとめ（例: 「Agent Inbox (3)」）、同名項目にはパッケージ名を添える。プレビュー付き
- ウィジェットは長押しドラッグで指に自由追従→サブグリッドへスナップ。新規追加は現在表示中のページの空きマスへ（ページ境界をまたがない）。配置先ページへ自動で横スクロール
- **8方向ハンドル**（上下左右 + 四隅）でリサイズ。スナップ単位は設定「配置の細かさ」で 1セル / 1/2 / 1/4 セルから選択（既定 1/2）
- 重なりは相手を押しのけるか元位置へ戻す。ロック / 削除（6秒以内 Undo で元の位置に復元）
- 余白は設定から（0〜32dp、既定 0 = 隙間なく）。変更すると提供元へサイズを再通知
- ウィジェット内スクロール対応（触れている間はホーム側のスクロールを止める）
- 編集モード中は指定したウィジェットのタッチを shield で遮り、ドラッグ/リサイズ操作に専念できる

### 設定 / その他
- 設定画面（ホーム右上ギア / ドロワー検索行のギア / ホームメニューから）: ホーム列数・行数（縦横別）・ページ数、ドロワー列数、時計/検索バー/アプリ名（ホーム・ドロワー別）の表示、アイコンの大きさ5段階、ウィジェット余白、配置の細かさ、ドック（段数・太さ・位置・追従）、スワイプでドロワー、ドロワーを名前順、最近使ったアプリ行、ダブルタップで画面オフ、アップデート確認、バックアップ/復元
- バックアップ/復元（SAF、JSON）: 設定・ホーム配置・フォルダ・お気に入り・ドック・非表示アプリ・ドロワー順を保存。ウィジェット配置（IDは端末固有）と最近使ったアプリは除外
- 自動アップデート: 起動時に GitHub Releases を確認し、新バージョンがあればホーム上部に通知 → 「更新する」でダウンロード→インストーラ起動
- HOMEボタン再押下でドロワー/検索/ダイアログをリセット（Backキーは開いているレイヤーを閉じる）
- ダイアログ類は共通のダークカードUI（`ScrimDialog`、アニメーション付き）。画面内オーバーレイで Back キー/スクリムタップで閉じる

## 権限

| 権限 | 用途 |
|---|---|
| INTERNET | GitHub Releases API の更新チェックと APK ダウンロードのみ |
| REQUEST_INSTALL_PACKAGES | ダウンロードした更新APKのインストール |
| REQUEST_DELETE_PACKAGES | アンインストール確認画面（ACTION_DELETE）を開くため（Android 11+で必須） |
| BIND_APPWIDGET | ウィジェットホスト（AppWidgetHost） |
| EXPAND_STATUS_BAR | ホームのスワイプダウンで通知シェードを下ろすため |
| アクセシビリティサービス（任意） | 余白ダブルタップで画面オフ（`ScreenLockService`）。設定画面から有効化 |

広告SDK・解析SDK・位置情報・連絡先などへのアクセスは無し。
- `AndroidManifest.xml` の `<queries>` に MAIN/LAUNCHER と APPWIDGET_UPDATE を宣言（Android 11+で端末内のランチャーアプリ・ウィジェット提供元を列挙するため）
- 非表示アプリの無効化/有効化・一括アンインストールは `su`（Magisk 等）経由。権限が無い場合は失敗をトースト表示

## 構成

- `app/src/main/java/jp/kirin/ethereal/MainActivity.kt` — Activity、ライフサイクル、WidgetHostManager の所有、ウィジェット復元の再試行
- `app/src/main/java/jp/kirin/ethereal/LauncherUi.kt` — Compose UI ルート（Home / Drawer / LauncherGrid / AppCell / FolderCell / AppDialog / ピンチジェスチャ / 通知シェード / 更新通知）
- `app/src/main/java/jp/kirin/ethereal/HomeGrid.kt` — ホームのページ式キャンバス（アイコン/フォルダ配置、ドラッグ、ページ送り、ウィジェット配置・ドラッグ・8ハンドルリサイズ、編集シールド、ゴミ箱、余白ジェスチャ、ページドット）
- `app/src/main/java/jp/kirin/ethereal/WidgetHostManager.kt` — AppWidgetHost ラッパー（割当・bind・設定・ビュー生成・サブグリッド単位のサイズ/位置永続化・復元）
- `app/src/main/java/jp/kirin/ethereal/WidgetPreview.kt` — ウィジェット提供元のプレビュー生成
- `app/src/main/java/jp/kirin/ethereal/Dock.kt` / `DockStore.kt` — ドックUI（配置・太さ・並び替え・ホームからのドロップ受け）と永続化
- `app/src/main/java/jp/kirin/ethereal/Overview.kt` — ホームメニューのページオーバービュー（スナップショット受け渡し、タップでジャンプ）
- `app/src/main/java/jp/kirin/ethereal/ScrimDialog.kt` — 画面内オーバーレイの共通ダイアログ基盤（スクリム、Back、アニメーション）
- `app/src/main/java/jp/kirin/ethereal/DialogComponents.kt` — 汎用ダイアログ（テキスト入力、アプリ複数選択、フォルダ管理、非表示アプリ管理、一括操作）
- `app/src/main/java/jp/kirin/ethereal/HomeMenu.kt` — ホーム長押しメニュー（オーバービュー / ページ追加・削除）
- `app/src/main/java/jp/kirin/ethereal/SettingsDialog.kt` — 設定ダイアログ（セクション: ホーム / アイコンとドロワー / ドック / ウィジェット / アップデート / バックアップと復元）
- `app/src/main/java/jp/kirin/ethereal/SettingsStore.kt` — 設定の永続化（列数・行数・余白・配置の細かさ・ページ数・ドック・ジェスチャ・表示切替）
- `app/src/main/java/jp/kirin/ethereal/HomeLayoutStore.kt` / `Favorites.kt` / `Folders.kt` / `RecentStore.kt` / `DrawerOrderStore.kt` — ホーム配置・お気に入り・フォルダ・最近使ったアプリ・ドロワー順の永続化
- `app/src/main/java/jp/kirin/ethereal/AppRepository.kt` — ランチャー対象アプリの列挙・起動・アプリ情報・アンインストール
- `app/src/main/java/jp/kirin/ethereal/AppAdmin.kt` / `AppVisibility.kt` — su 経由の無効化/有効化・アンインストール、非表示アプリ管理
- `app/src/main/java/jp/kirin/ethereal/SearchUtil.kt` — 検索の正規化・トークン一致・ランキング
- `app/src/main/java/jp/kirin/ethereal/BackupManager.kt` — 設定/レイアウトの JSON エクスポート・インポート
- `app/src/main/java/jp/kirin/ethereal/UpdateChecker.kt` — GitHub Releases の更新確認
- `app/src/main/java/jp/kirin/ethereal/ScreenLockService.kt` — 画面オフ用 AccessibilityService
- `app/src/main/java/jp/kirin/ethereal/ShortcutsHelper.kt` — アイコン長押しのショートカット一覧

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
# 配布用: :app:assembleRelease（R8 で約4分、app-release.apk）
```

## 実機インストール

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
# 既定ランチャー設定後、ウィジェットのbindが弾かれる環境（MIUI等）では:
adb shell appwidget grantbind --package jp.kirin.ethereal --user 0
```

## 既知の制約

- 配布APKは release 署名 + R8/リソース圧縮（v0.10.0〜）。APKは約2.4MB
- v0.9.0以前は毎回異なる debug 鍵で署名されていたため、v0.10.0 は上書きインストール不可（一度アンインストールが必要）。v0.10.0 以降は固定鍵なので上書き更新できる
- ウィジェット配置とウィジェットIDはバックアップ対象外（AppWidgetHost の ID は端末固有のため）。バックアップ復元後はウィジェットを手で追加し直す
- ウィジェットのピッカーは同名アプリを1グループに統合表示するため、同名で別パッケージのウィジェットはパッケージ名の添字で見分ける
- ドロワーの名前順は NFKC＋カナ→ひらがな正規化のみ。漢字で始まるアプリ名は「他」グループになる
- ドロワー最上段の「最近使ったアプリ」行は名前順ソートの対象外（使用順）
- 非表示アプリの無効化／一括アンインストールは `su` が応答できる環境（Magisk 等）でのみ動作。Magisk の su 許可ダイアログに応答しないと拒否が記憶される
- MIUI でサードパーティランチャーを既定にすると、タスクキューの長押しメニューが効かなくなる（OS側の既知挙動）
