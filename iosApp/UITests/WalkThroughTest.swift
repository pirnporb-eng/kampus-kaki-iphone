import XCTest

/// Uses the app on a simulated iPhone like a student does, and keeps a picture of each step.
final class WalkThroughTest: XCTestCase {

    private let app = XCUIApplication()
    private let phone = XCUIApplication(bundleIdentifier: "com.apple.springboard") // the Home Screen and its questions

    override func setUp() {
        continueAfterFailure = false
    }

    func test1FirstDay() {
        app.launch()
        let withoutAccount = app.buttons["Use without an account"]
        if withoutAccount.waitForExistence(timeout: 20) { withoutAccount.tap() }

        let start = app.buttons["Start my semester"]
        XCTAssertTrue(start.waitForExistence(timeout: 20))
        picture("1 setup")
        for _ in 0..<4 where !start.isHittable { app.swipeUp() }
        start.tap()

        let allow = phone.buttons["Allow"]
        XCTAssertTrue(allow.waitForExistence(timeout: 10), "the iPhone asks about notifications")
        allow.tap()

        let add = app.descendants(matching: .any)["Add deadline"].firstMatch
        XCTAssertTrue(add.waitForExistence(timeout: 10))
        picture("2 home")
        add.tap()

        XCTAssertTrue(app.descendants(matching: .any)["Save deadline"].waitForExistence(timeout: 10))
        picture("3 add deadline")

        for tab in ["Timetable", "Bus", "Marks"] {
            app.terminate()
            app.launch()
            let button = app.descendants(matching: .any)[tab].firstMatch
            XCTAssertTrue(button.waitForExistence(timeout: 20), "the app opens again without the setup")
            button.tap()
            sleep(1)
            picture("4 \(tab)")
        }
    }

    /// Plans a real reminder, closes the app and waits until the iPhone shows it.
    func test2ReminderComesWhenTheAppIsClosed() {
        app.launch()
        let settings = app.descendants(matching: .any)["Settings"].firstMatch
        XCTAssertTrue(settings.waitForExistence(timeout: 20))
        settings.tap()
        let test = app.buttons["Real reminder in 10 seconds"]
        sleep(1)
        picture("5 settings")
        // The list only makes the rows on the screen, so the button does not exist before it is scrolled to
        for _ in 0..<20 where !(test.exists && test.isHittable) { app.swipeUp() }
        XCTAssertTrue(test.exists)
        picture("6 reminder button")
        test.tap()
        XCUIDevice.shared.press(.home)
        let banner = phone.descendants(matching: .any).matching(identifier: "NotificationShortLookView").firstMatch
        XCTAssertTrue(banner.waitForExistence(timeout: 30))
        picture("7 reminder")
    }

    private func picture(_ name: String) {
        let attachment = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
