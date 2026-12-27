mkdir -p out; python3 serve.py old/public 8201 > out/s1.txt 2>&1 & python3 serve.py new 8202 > out/s2.txt 2>&1 &
xcrun simctl list devices available > out/devices.txt
ID=$(xcrun simctl list devices available | grep -E 'iPhone 1[67] Pro \(' | tail -1 | grep -oE '[0-9A-F-]{36}'); echo $ID
xcrun simctl boot $ID; xcrun simctl bootstatus $ID -b >/dev/null; xcrun simctl ui $ID appearance dark
xcodebuild test -project T.xcodeproj -scheme Host -destination "id=$ID" -resultBundlePath out/r.xcresult CODE_SIGNING_ALLOWED=NO 2>&1 | tail -60 | tee out/log.txt; true
