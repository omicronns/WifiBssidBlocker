# Usage

Set blocked BSSIDS via adb:

```
adb shell cmd wifi start-scan && sleep 3 && adb shell cmd wifi list-scan-results
adb shell su -c setprop persist.wifibssidblocker.bssids "aa:bb:cc:dd:ee:ff,00:11:22:33:44:55"
```
