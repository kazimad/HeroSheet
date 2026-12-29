import XCTest

/// Smoke test: build a level 1 Paladin through the wizard and land on the sheet.
/// Mirrors androidApp's CreateCharacterSmokeTest.
final class CreateCharacterUITests: XCTestCase {
    func testCreatesAPaladin() {
        let app = XCUIApplication()
        app.launch()

        // With saved characters the app opens the last sheet: go back to the list.
        if app.staticTexts["Hit Points"].waitForExistence(timeout: 5) {
            app.navigationBars.buttons.element(boundBy: 0).tap()
        }
        XCTAssertTrue(app.buttons["New"].waitForExistence(timeout: 30))
        app.buttons["New"].tap()

        app.buttons["Paladin"].tap()
        app.buttons["Next"].tap()
        app.buttons["Dwarf"].tap()
        app.buttons["Next"].tap()
        app.buttons["Acolyte"].tap()
        // Background ability score increase: +1 to each of the three offered scores.
        let plus = app.buttons.matching(identifier: "+")
        for i in 0..<3 { plus.element(boundBy: i).tap() }
        app.buttons["Next"].tap()
        app.buttons["Standard Array"].tap()
        app.buttons["Next"].tap()
        app.buttons["Athletics"].tap()
        app.buttons["Insight"].tap()
        app.buttons["Next"].tap()
        app.buttons["Next"].tap() // equipment: default option A
        let name = app.textFields["Name"]
        name.tap()
        name.typeText("Test Hero")
        app.buttons["Create"].tap()

        XCTAssertTrue(app.staticTexts["Hit Points"].waitForExistence(timeout: 15))
        XCTAssertTrue(app.staticTexts["Paladin 1"].exists)
    }
}
