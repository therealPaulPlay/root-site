import { Capacitor, registerPlugin } from "@capacitor/core";

// Native plugin that skips/silences a product's notifications while this device is at home
export const AtHomeDetection = Capacitor.isNativePlatform() ? registerPlugin("AtHomeDetection") : null;
