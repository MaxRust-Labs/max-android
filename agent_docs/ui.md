# Compose UI

Start with [MaxTheme](../app/src/main/java/dev/maxgram/app/ui/theme/MaxTheme.kt), shared [components](../app/src/main/java/dev/maxgram/app/ui/components/) and [TelegramNavigationHost](../app/src/main/java/dev/maxgram/app/ui/navigation/TelegramNavigationHost.kt). Reuse typography, color roles, insets and navigation behavior.

Keep rendering driven by state. Send actions through the ViewModel. Avoid starting network requests during recomposition. Preserve stable item identities, scroll position and draft text across navigation.

Check light and dark themes with synthetic data. Compare the same screen size, font scale, locale and state before and after the change. Exercise large text, keyboard insets, system back, edge swipes, long press and vertical scrolling. Check accessible labels and touch targets.

For login changes cover country selection, pasted numbers, deletion within a mask, invalid input, proxy errors and retry. Never trigger a real login in CI. Record the device, Android version and tested states in the PR.
