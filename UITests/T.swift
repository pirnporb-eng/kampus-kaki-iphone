import XCTest
final class T: XCTestCase {
    let safari = XCUIApplication(bundleIdentifier: "com.apple.mobilesafari")
    let board = XCUIApplication(bundleIdentifier: "com.apple.springboard")
    override func setUp() { continueAfterFailure = true }
    func pic(_ n: String) { let a = XCTAttachment(screenshot: XCUIScreen.main.screenshot()); a.name = n; a.lifetime = .keepAlways; add(a) }
    func dump(_ app: XCUIApplication, _ n: String) { let a = XCTAttachment(string: app.debugDescription); a.name = n + ".txt"; a.lifetime = .keepAlways; add(a) }
    func tap(_ app: XCUIApplication, _ names: [String], _ wait: TimeInterval = 6) -> Bool {
        for n in names { let e = app.descendants(matching: .any).matching(NSPredicate(format: "label == %@ OR identifier == %@", n, n)).firstMatch
            if e.waitForExistence(timeout: wait) { if e.isHittable { e.tap() } else { e.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5)).tap() }; return true } }
        return false
    }
    func run(_ port: Int, _ v: String) {
        safari.launch(); sleep(2)
        XCUIDevice.shared.system.open(URL(string: "http://127.0.0.1:\(port)/")!); sleep(6)
        _ = tap(safari, ["Continue", "Not Now"], 1); pic("\(v) 1 safari")
        if !tap(safari, ["ShareButton", "Share"], 3) { _ = tap(safari, ["MoreMenuButton", "More", "Page Menu"], 3); sleep(1); pic("\(v) menu"); _ = tap(safari, ["ShareButton", "Share"], 4) }
        sleep(2); pic("\(v) 2 share")
        if !tap(safari, ["Add to Home Screen"], 3) { _ = tap(safari, ["View More", "More"], 2); for _ in 0..<3 { safari.swipeUp() }; pic("\(v) 2b"); if !tap(safari, ["Add to Home Screen"], 3) { dump(safari, "\(v) share") } }
        sleep(2); pic("\(v) 3 add")
        if !tap(safari, ["Add"], 4) { _ = tap(board, ["Add"], 4) }
        sleep(3); XCUIDevice.shared.press(.home); sleep(2); pic("\(v) 4 home screen")
        let icons = board.icons.matching(NSPredicate(format: "label == 'Kampus Kaki'")); if icons.count == 0 { board.swipeLeft(); sleep(1) }
        let icon = icons.element(boundBy: max(0, icons.count - 1)); if icon.waitForExistence(timeout: 5) { icon.tap() } else { dump(board, "\(v) board") }
        sleep(9); pic("\(v) 5 welcome")
        let web = XCUIApplication(bundleIdentifier: "com.apple.webapp"); let w = web.state == .runningForeground ? web : board
        func at(_ x: CGFloat, _ y: CGFloat) { board.coordinate(withNormalizedOffset: CGVector(dx: x, dy: y)).tap() }
        if !tap(w, ["Use without an account"], 4) { dump(w, "\(v) web"); at(0.5, 0.75) }
        sleep(3); pic("\(v) 6 setup")
        if !tap(w, ["Start my semester"], 4) { dump(w, "\(v) web2") }
        sleep(2); _ = tap(board, ["Allow"], 4); sleep(4); pic("\(v) 7 home")
        _ = tap(w, ["Bus"], 3); sleep(2); pic("\(v) 8 bus")
        _ = tap(w, ["Deadlines"], 3); sleep(2); _ = tap(w, ["Settings"], 3); sleep(2); pic("\(v) 9 settings")
        web.terminate()
    }
    func test1Old() { run(8201, "old") }
    func test2New() { run(8202, "new") }
}
