package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.qodex.engine.runtime.ExecutionRequest
import com.example.qodex.engine.runtime.ExecutionSandboxConfig
import com.example.qodex.engine.runtime.RuntimeExecutionResult
import com.example.qodex.engine.runtime.modules.CToolchainModule
import com.example.qodex.engine.runtime.modules.CppToolchainModule
import com.example.qodex.engine.runtime.modules.ExtraLanguagesModules
import com.example.qodex.engine.runtime.modules.PhpRuntimeModule
import com.example.qodex.model.CodeLanguage
import com.example.qodex.model.IdeSettings
import com.example.qodex.model.RuntimeInstallStatus
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart4Test {

    @get:Rule
    val tempDir = TemporaryFolder()

    private fun createExecutableDummyBinary(dir: File, name: String): File {
        val file = File(dir, name)
        file.writeText("#!/bin/sh\nexit 0\n")
        file.setExecutable(true)
        return file
    }

    @Test
    fun a13_modulesReturningNativeSetupRequiredMustNotReportActive() = runTest {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val nativeDir = tempDir.newFolder("native_libs")
        val origNativeDir = context.applicationInfo.nativeLibraryDir
        val projectRoot = tempDir.newFolder("project")
        val buildDir = tempDir.newFolder("build")

        try {
            context.applicationInfo.nativeLibraryDir = nativeDir.absolutePath

            val modulesToCheck = listOf(
                CToolchainModule to Pair("libqodex_clang.so", CodeLanguage.C),
                CppToolchainModule to Pair("libqodex_clangpp.so", CodeLanguage.CPP),
                ExtraLanguagesModules.rust to Pair("libqodex_rustc.so", CodeLanguage.RUST),
                ExtraLanguagesModules.perl to Pair("libqodex_perl.so", CodeLanguage.PERL),
                ExtraLanguagesModules.ruby to Pair("libqodex_ruby.so", CodeLanguage.RUBY)
            )

            modulesToCheck.forEach { (module, meta) ->
                val (soName, language) = meta
                createExecutableDummyBinary(nativeDir, soName)
                val probe = module.probeAvailability(context)
                val srcFile = File(projectRoot, "main.${language.extensions.first()}").apply {
                    writeText("/* test */")
                }
                val result = module.prepareAndExecute(
                    context = context,
                    request = ExecutionRequest(
                        projectId = "p1",
                        fileName = srcFile.name,
                        relativePath = srcFile.name,
                        absolutePath = srcFile.absolutePath,
                        projectRootPath = projectRoot.absolutePath,
                        sourceCode = "/* test */",
                        language = language,
                        settings = IdeSettings()
                    ),
                    sandbox = ExecutionSandboxConfig(
                        isolated = true,
                        maxMemoryMb = 128,
                        controlledFileAccess = true,
                        restrictNetwork = true,
                        projectRootPath = projectRoot.absolutePath,
                        buildWorkspacePath = buildDir.absolutePath
                    )
                )

                if (result is RuntimeExecutionResult.NativeSetupRequired) {
                    assertNotEquals(
                        "${module.spec.name} returned NativeSetupRequired so probeAvailability must NOT be ACTIVE",
                        RuntimeInstallStatus.ACTIVE,
                        probe.status
                    )
                    assertFalse(
                        "${module.spec.name} returned NativeSetupRequired so isAvailable must be false",
                        probe.isAvailable
                    )
                }
            }

            // PHP module executes the binary directly when present, so ACTIVE is honest there.
            createExecutableDummyBinary(nativeDir, "libqodex_php8.so")
            val phpProbe = PhpRuntimeModule.probeAvailability(context)
            assertTrue("PhpRuntimeModule executes libqodex_php8.so directly", phpProbe.isAvailable)
        } finally {
            context.applicationInfo.nativeLibraryDir = origNativeDir
        }
    }
}
