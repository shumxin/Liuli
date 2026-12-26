import { ArkUIViewController } from "compose/src/main/cpp/types/libcompose_arkui_utils";

export const MainArkUIViewController: () => ArkUIViewController;
export const UpdateSystemBarInsets: (leftPx: number, topPx: number, rightPx: number, bottomPx: number) => void;
export const SetDarkThemeObserver: (callback?: (isDark: boolean) => void) => void;
