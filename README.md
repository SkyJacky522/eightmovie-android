  # 八影短劇 Android App (`EightMovieAndroid`)

原生 Android（Kotlin + Jetpack Compose + Media3 ExoPlayer）短劇瀏覽與播放應用程式，串接 [八影短劇網 (8movie.com)](https://8movie.com/)。

## 功能特色

- **首頁分類瀏覽**：自動解析最新更新、熱門短劇、穿越古代、都市情愛、復仇爽劇、玄幻武俠、奇幻懸疑等分類區塊。
- **分類無限滾動分頁**：支援 `/movies/<category>/<page>.html` 自動載入下一頁。
- **關鍵字搜尋**：支援 `/search/?key=...&page=...` 即時搜尋與分頁。
- **短劇詳情頁**：顯示封面、集數、完結狀態、標籤、劇情簡介與相關短劇推薦。
- **原生直式播放器**：
  - 使用 `androidx.media3` (ExoPlayer) + `OkHttpDataSource` 串流 `.mp4` 影片。
  - 自動注入 `Referer: https://8movie.com/` 請求標頭以通過 CDN 防盜鏈驗證。
  - 支援 WebVTT (`.vtt`) 外掛字幕載入、播畢自動跳轉下一集與快速選集面板。

## 技術棧

- **語言**：Kotlin 2.0.21
- **UI**：Jetpack Compose + Material 3（深色主題）+ Navigation Compose
- **圖片載入**：Coil Compose（共用含 `Referer` 的 `OkHttpClient`）
- **HTML / JSON 解析**：Jsoup + `org.json`
- **影音播放**：Media3 ExoPlayer 1.5.0 + `media3-datasource-okhttp`

## 建置方式

### 使用 Android Studio
1. 開啟 Android Studio，選擇 **Open** 並選取本專案資料夾。
2. 等待 Gradle Sync 完成（建議 JDK 17、Android SDK 35）。
3. 點擊 **Run** 部署到模擬器或實體手機。

### 使用 GitHub Actions
推送至 GitHub 後，`.github/workflows/android-build.yml` 會自動執行 `gradle assembleDebug` 並產出 `app-debug-apk` 下載成品。
