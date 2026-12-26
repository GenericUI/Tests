package com.nexustools.genericui.tests

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.InputGroup
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import kotlin.math.abs

@JestSuite
val inputGroupHorizontalLayoutSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "InputGroupHorizontalLayoutTest",
    visualOnWindows = false
) {

    it("placesBrowseButtonStrictlyToRightOfTextFieldOnSameHorizontalRow", timeoutMs = 15_000L) {
        val pathField = TextField().apply {
            placeholder = "Select output path..."
        }
        val browseButton = Button("Browse...")
        val inputGroup = InputGroup().apply {
            addChild(pathField)
            addChild(browseButton)
        }
        val host = VStack().apply {
            addChild(inputGroup)
        }

        val appCtrl = launchApp(visualOnWindows = false) {
            Application(initialContent = host, title = "InputGroup Horizontal Layout")
        }
        val scene = JestElectricComponentSnapshotRenderer.renderApplicationScene(appCtrl.app, width = 640, height = 240)
        val fieldBounds = scene.nodes.first { it.component === pathField }
        val buttonBounds = scene.nodes.first { it.component === browseButton }

        expect(fieldBounds.w > 0).toBe(true)
        expect(buttonBounds.w > 0).toBe(true)
        expect(buttonBounds.x >= fieldBounds.x + fieldBounds.w - 1).toBe(true)

        val fieldCenterY = fieldBounds.y + (fieldBounds.h / 2.0)
        val buttonCenterY = buttonBounds.y + (buttonBounds.h / 2.0)
        expect(abs(fieldCenterY - buttonCenterY) <= 4.0).toBe(true)
    }
}
