package ai.zamdai

import android.app.Application
import com.facebook.react.PackageList
import com.facebook.react.ReactApplication
import com.facebook.react.ReactHost
import com.facebook.react.ReactNativeApplicationEntryPoint.loadReactNative
import com.facebook.react.common.JavascriptException
import com.facebook.react.common.assets.ReactFontManager
import com.facebook.react.defaults.DefaultReactHost.getDefaultReactHost
import ai.zamdai.crash.JsCrashFrames
import ai.zamdai.download.DownloadManagerPackage
import ai.zamdai.localdream.LocalDreamPackage
import ai.zamdai.pdf.PDFExtractorPackage
import ai.zamdai.litert.LiteRTPackage
import ai.zamdai.devicememory.DeviceMemoryPackage
import ai.zamdai.problemreport.ProblemReportPackage
import ai.zamdai.mediashare.MediaSharePackage
import ai.zamdai.clipboard.SyncClipboardPackage
import ai.zamdai.scribe.ScribeEntryPackage
import ai.zamdai.directory.SyncDirectorySourcePackage
import ai.zamdai.downloads.SyncDownloadsPackage
import ai.zamdai.sync.BlobChannelPackage
import ai.zamdai.screenshot.SyncScreenshotPackage
import ai.zamdai.sync.MeshResidencyPackage
import ai.zamdai.enginepack.EnginePackBoot
import ai.zamdai.enginepack.EnginePackPackage

class MainApplication : Application(), ReactApplication {

  override val reactHost: ReactHost by lazy {
    getDefaultReactHost(
      context = applicationContext,
      packageList =
        PackageList(this).packages.apply {
          // Packages that cannot be autolinked yet can be added manually here, for example:
          add(DownloadManagerPackage())
          add(LocalDreamPackage())
          add(ai.offgridmobile.video.VideoGenerationPackage())
          add(PDFExtractorPackage())
          add(LiteRTPackage())
          add(DeviceMemoryPackage())
          add(ai.offgridmobile.hardwarekeyboard.HardwareKeyboardPackage())
          add(ProblemReportPackage())
          add(MediaSharePackage())
          add(SyncClipboardPackage())
          add(ScribeEntryPackage())
          add(SyncDirectorySourcePackage())
          add(MeshResidencyPackage())
          add(SyncScreenshotPackage())
          add(SyncDownloadsPackage())
          add(BlobChannelPackage())
          add(EnginePackPackage())
          add(ai.offgridmobile.bundledmodel.BundledModelPackage())
          add(ai.offgridmobile.reinstall.ReinstallStorePackage())
        },
      // A fatal JS error still crashes the app, as React Native's default does, but with its JS
      // stack as frames so Play Console can show and group it.
      exceptionHandler = { error ->
        throw if (error is JavascriptException) JsCrashFrames.withJsFrames(error) else error
      },
    )
  }

  override fun onCreate() {
    super.onCreate()
    // Before React Native: llama.rn reads the engine-pack folder when it first loads its libraries.
    EnginePackBoot.apply(this)
    // The brand faces as font families, so fontFamily "Geist" + fontWeight picks the right file, as on iOS.
    ReactFontManager.getInstance().addCustomFont(this, "Geist", R.font.geist)
    ReactFontManager.getInstance().addCustomFont(this, "Geist Mono", R.font.geist_mono)
    loadReactNative(this)
  }
}
