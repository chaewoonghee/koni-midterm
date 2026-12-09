import importlib.util
import tempfile
import unittest
from pathlib import Path


CHECKER = Path(__file__).parents[1] / "check_architecture.py"
spec = importlib.util.spec_from_file_location("architecture", CHECKER)
architecture = importlib.util.module_from_spec(spec)
spec.loader.exec_module(architecture)


class ArchitectureTest(unittest.TestCase):
    def setUp(self):
        scratch = CHECKER.parent / "build" / "test-temp"
        scratch.mkdir(parents=True, exist_ok=True)
        self.temp = tempfile.TemporaryDirectory(dir=scratch)
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.put("settings.gradle.kts", 'include(":app", ":core", ":adapters", ":testkit")')
        for module in ("app", "core", "adapters", "testkit"):
            self.put(f"{module}/build.gradle.kts", "")
        self.put("app/build.gradle.kts", 'implementation(project(":core"))\nimplementation(project(":adapters"))')
        self.put("adapters/build.gradle.kts", 'implementation(project(":core"))')
        self.put("testkit/build.gradle.kts", 'api(project(":core"))')

    def put(self, path, content):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(content, encoding="utf-8")

    def test_valid_hexagonal_graph(self):
        self.assertEqual([], architecture.check(self.root))

    def test_android_import_is_rejected_in_core(self):
        self.put("core/src/main/kotlin/Bad.kt", "import android.content.Context")
        self.assertTrue(any("core import" in e for e in architecture.check(self.root)))

    def test_fully_qualified_sdk_access_is_rejected(self):
        self.put("core/src/main/kotlin/Bad.kt", "val context: android.content.Context? = null")
        self.assertTrue(any("core SDK" in e for e in architecture.check(self.root)))

    def test_ui_cannot_reach_adapter_or_composition_root(self):
        for forbidden in ("com.koni.adapters.LocalInfo", "com.koni.app.di.AppContainer"):
            with self.subTest(forbidden=forbidden):
                self.put("app/src/main/kotlin/com/koni/app/ui/Bad.kt", f"import {forbidden}")
                self.assertTrue(any("UI boundary" in e for e in architecture.check(self.root)))

    def test_adapter_is_allowed_in_composition_root(self):
        self.put("app/src/main/kotlin/com/koni/app/di/AppContainer.kt", "import com.koni.adapters.LocalInfo")
        self.assertEqual([], architecture.check(self.root))

    def test_debug_production_source_has_the_same_boundary(self):
        self.put("app/src/debug/kotlin/com/koni/app/ui/Bad.kt", "import com.koni.adapters.LocalInfo")
        self.assertTrue(any("UI boundary" in e for e in architecture.check(self.root)))

    def test_nested_ui_di_directory_is_not_a_composition_root(self):
        self.put("app/src/main/kotlin/com/koni/app/ui/di/Bad.kt", "import com.koni.adapters.LocalInfo")
        self.assertTrue(any("UI boundary" in e for e in architecture.check(self.root)))

    def test_core_cannot_hide_android_library_behind_catalog_alias(self):
        self.put("gradle/libs.versions.toml", '[libraries]\nplatform = { module = "androidx.room:room-runtime", version = "2.8.0" }\n')
        self.put("core/build.gradle.kts", "implementation(libs.platform)")
        self.assertTrue(any("core build" in e for e in architecture.check(self.root)))

    def test_test_sources_can_import_concrete_fixtures(self):
        self.put("app/src/androidTest/kotlin/com/koni/app/ui/Probe.kt", "import com.koni.adapters.LocalInfo")
        self.assertEqual([], architecture.check(self.root))

    def test_core_cannot_depend_on_android_plugin_or_library(self):
        self.put("core/build.gradle.kts", 'plugins { alias(libs.plugins.android.library) }\nimplementation("androidx.room:room-runtime:2.8.0")')
        self.assertTrue(any("core build" in e for e in architecture.check(self.root)))

    def test_cycle_and_reversed_dependency_are_rejected(self):
        self.put("core/build.gradle.kts", 'implementation(project(":adapters"))')
        errors = architecture.check(self.root)
        self.assertTrue(any("dependency" in e for e in errors))
        self.assertTrue(any("cycle" in e for e in errors))

    def test_testkit_cannot_be_a_production_dependency(self):
        self.put("app/build.gradle.kts", 'implementation(project(":testkit"))')
        self.assertTrue(any("testkit" in e for e in architecture.check(self.root)))

    def test_test_dependency_is_allowed(self):
        self.put("app/build.gradle.kts", 'testImplementation(project(":testkit"))')
        self.assertEqual([], architecture.check(self.root))

    def test_global_scope_is_rejected(self):
        self.put("adapters/src/main/kotlin/Bad.kt", "kotlinx.coroutines.GlobalScope.launch {}")
        self.assertTrue(any("GlobalScope" in e for e in architecture.check(self.root)))

    def test_comments_and_strings_are_not_code(self):
        self.put("core/src/main/kotlin/Good.kt", '// import android.content.Context\nval example = "android.content.Context"')
        self.assertEqual([], architecture.check(self.root))


if __name__ == "__main__":
    unittest.main()
