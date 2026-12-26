import { AbilityConstant, ConfigurationConstant, UIAbility, Want } from '@kit.AbilityKit';
import { hilog } from '@kit.PerformanceAnalysisKit';
import { window } from '@kit.ArkUI';
import { SetDarkThemeObserver, UpdateSystemBarInsets } from 'libentry.so';

const DOMAIN = 0x0000;

export default class EntryAbility extends UIAbility {
  private mainWindow: window.Window | null = null;
  private isDarkTheme: boolean = true;
  private appliedDarkTheme: boolean | null = null;
  private readonly avoidAreaListener = (): void => {
    this.syncSystemBarInsets();
  };

  onCreate(want: Want, launchParam: AbilityConstant.LaunchParam): void {
    this.context.getApplicationContext().setColorMode(ConfigurationConstant.ColorMode.COLOR_MODE_NOT_SET);
    hilog.info(DOMAIN, 'LiuliHost', '%{public}s', 'Ability onCreate');
  }

  onWindowStageCreate(windowStage: window.WindowStage): void {
    try {
      const win = windowStage.getMainWindowSync();
      this.mainWindow = win;
      win.setWindowLayoutFullScreen(true).catch((e: Error) => {
        hilog.error(DOMAIN, 'LiuliHost', 'setWindowLayoutFullScreen failed: %{public}s', JSON.stringify(e));
      });
      this.applySystemBarAppearance(this.isDarkTheme);
      this.syncSystemBarInsets();
      win.on('avoidAreaChange', this.avoidAreaListener);
    } catch (e) {
      hilog.error(DOMAIN, 'LiuliHost', 'Failed to configure immersive window: %{public}s', JSON.stringify(e));
    }

    SetDarkThemeObserver((isDark: boolean) => {
      this.isDarkTheme = isDark;
      if (this.appliedDarkTheme !== isDark) {
        this.applySystemBarAppearance(isDark);
      }
    });

    windowStage.loadContent('pages/Index', (err) => {
      if (err.code) {
        hilog.error(DOMAIN, 'LiuliHost', 'Failed to load content: %{public}s', JSON.stringify(err));
        return;
      }
      // Re-apply full-screen & avoid-area insets once the ArkUI page content is attached.
      if (this.mainWindow) {
        this.mainWindow.setWindowLayoutFullScreen(true).catch(() => {});
        this.applySystemBarAppearance(this.isDarkTheme);
        this.syncSystemBarInsets();
      }
    });
  }

  onWindowStageDestroy(): void {
    SetDarkThemeObserver(undefined);
    if (this.mainWindow) {
      try {
        this.mainWindow.off('avoidAreaChange', this.avoidAreaListener);
      } catch (_) {
        // Ignore teardown errors if window is already destroyed.
      }
      this.mainWindow = null;
    }
  }

  private applySystemBarAppearance(isDark: boolean): void {
    const win = this.mainWindow;
    if (!win) {
      return;
    }
    this.appliedDarkTheme = isDark;
    const contentColor = isDark ? '#FFFFFF' : '#000000';
    const bgColor = isDark ? '#090B10' : '#F2F2F7';
    try {
      win.setWindowSystemBarProperties({
        statusBarColor: '#00000000',
        navigationBarColor: '#00000000',
        statusBarContentColor: contentColor,
        navigationBarContentColor: contentColor,
        isStatusBarLightIcon: isDark,
        isNavigationBarLightIcon: isDark,
      }).catch(() => {});
      win.setWindowBackgroundColor(bgColor);
    } catch (e) {
      hilog.error(DOMAIN, 'LiuliHost', 'applySystemBarAppearance failed: %{public}s', JSON.stringify(e));
    }
  }

  private syncSystemBarInsets(): void {
    const win = this.mainWindow;
    if (!win) {
      return;
    }
    try {
      const sys = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_SYSTEM);
      const cutout = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_CUTOUT);
      const nav = win.getWindowAvoidArea(window.AvoidAreaType.TYPE_NAVIGATION_INDICATOR);

      const topPx = Math.max(sys.topRect.height, cutout.topRect.height, 0);
      const bottomPx = Math.max(sys.bottomRect.height, nav.bottomRect.height, 0);
      const leftPx = Math.max(sys.leftRect.width, cutout.leftRect.width, 0);
      const rightPx = Math.max(sys.rightRect.width, cutout.rightRect.width, 0);

      UpdateSystemBarInsets(leftPx, topPx, rightPx, bottomPx);
    } catch (e) {
      hilog.error(DOMAIN, 'LiuliHost', 'syncSystemBarInsets failed: %{public}s', JSON.stringify(e));
    }
  }
}
