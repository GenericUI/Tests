package com.nexustools.genericui.tests

import com.nexustools.genericui.component.action.Button
import com.nexustools.genericui.component.form.TextField
import com.nexustools.genericui.component.layout.VStack
import com.nexustools.genericui.component.shell.Application
import com.nexustools.genericui.component.typography.Text
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@JestSuite
val transparentAutoThreadingComponentSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "TransparentAutoThreadingComponentTest",
    visualOnWindows = false
) {

    it("supportsDetachedZeroHopConstructionAndReadYourOwnWritesFromDispatchersDefault", timeoutMs = 15_000L) {
        // Detached construction must work with zero UI-thread hop even from Dispatchers.Default
        val detachedText = withContext(Dispatchers.Default) {
            Text("initial-detached").apply {
                text = "updated-detached"
            }
        }
        expect(detachedText.text).toEqual("updated-detached")

        val container = VStack()
        val label = Text("mounted-initial")
        val input = TextField()
        val button = Button("Initial Button")
        container.addChild(label)
        container.addChild(input)
        container.addChild(button)

        launchApp(visualOnWindows = false) {
            Application(initialContent = container, title = "Transparent Auto Threading")
        }

        val observedValues = withContext(Dispatchers.Default) {
            // Mutate mounted components directly from Dispatchers.Default without explicit withUiThread/runOnUiThread
            label.text = "mutated-from-default"
            input.value = "hello-auto-thread"
            button.text = "Clicked Ready"
            Triple(label.text, input.value, button.text)
        }

        expect(observedValues.first).toEqual("mutated-from-default")
        expect(observedValues.second).toEqual("hello-auto-thread")
        expect(observedValues.third).toEqual("Clicked Ready")
    }
}
