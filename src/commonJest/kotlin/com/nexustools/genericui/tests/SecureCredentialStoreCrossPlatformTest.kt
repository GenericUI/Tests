package com.nexustools.genericui.tests

import com.nexustools.genericui.core.GenericUI
import com.nexustools.genericui.enums.system.BackendTarget
import com.nexustools.genericui.exception.GenericUiException
import com.nexustools.genericui.exception.UnsupportedBackendCapabilityException
import com.nexustools.genericui.util.SecureCredentialStore
import com.nexustools.knode.jest.dsl.JestSuite
import com.nexustools.knode.jest.dsl.JestSuiteNode

@JestSuite
val secureCredentialStoreCrossPlatformSuite: JestSuiteNode = JestElectricRunner.suite(
    suiteName = "SecureCredentialStoreCrossPlatformTest",
    visualOnWindows = false
) {
    it("verifies SecureCredentialStore availability and contract on the active backend") {
        val factory = GenericUI.activeFactory
        expect(factory).toBeNotNull()
        val active = factory!!

        val serviceName = "GenericUI.CrossPlatformCredTest.${active.backendTarget.id}"
        val account = "test-account"
        val store = SecureCredentialStore(serviceName)

        try {
            if (active.backendTarget == BackendTarget.Swing || active.backendTarget == BackendTarget.Web) {
                expect(store.isAvailable).toBe(false)
                var threw = false
                try {
                    store.get(account)
                } catch (_: UnsupportedBackendCapabilityException) {
                    threw = true
                }
                expect(threw).toBe(true)
            } else {
                expect(store.isAvailable).toBe(true)
                expect(store.get(account)).toBeNull()
                expect(store.delete(account)).toBe(false)

                try {
                    store.set(account, "cross-platform-secret-1")
                    expect(store.get(account)).toBe("cross-platform-secret-1")

                    store.set(account, "cross-platform-secret-2")
                    expect(store.get(account)).toBe("cross-platform-secret-2")

                    expect(store.delete(account)).toBe(true)
                    expect(store.get(account)).toBeNull()
                    expect(store.delete(account)).toBe(false)
                } catch (e: GenericUiException) {
                    if (active.backendTarget == BackendTarget.Android &&
                        e.message?.contains("AndroidKeyStore not found") == true
                    ) {
                        // Robolectric 4.18.1 does not register the AndroidKeyStore JCA Security.Provider.
                        expect(e.message?.contains("AndroidKeyStore") == true).toBe(true)
                    } else {
                        throw e
                    }
                }
            }
        } finally {
            if (store.isAvailable) {
                store.delete(account)
            }
            store.dispose()
        }
    }
}
