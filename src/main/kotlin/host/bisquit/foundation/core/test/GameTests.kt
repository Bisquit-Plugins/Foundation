package host.bisquit.foundation.core.test

import host.bisquit.foundation.Foundation
import java.lang.annotation.ElementType
import java.lang.reflect.InvocationTargetException
import java.util.function.Consumer
import net.minecraft.core.Holder
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.gametest.framework.TestEnvironmentDefinition
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Rotation
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModList
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.registries.DeferredRegister
import org.objectweb.asm.Type

/**
 * Marks a `@JvmStatic` function `(GameTestHelper) -> Unit` of a registered test class as a game test, run in the
 * [CoreGameTests.EMPTY] structure. Tests with the same [batch] run together, apart from all others.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class GameTest(val timeoutTicks: Int = 100, val skyAccess: Boolean = false, val batch: String = "")

/** A game test built at registration time, for tests generated from registry contents. */
class DynamicTest(val name: String, val batch: String = "", val timeoutTicks: Int = 100, val skyAccess: Boolean = false, val run: (GameTestHelper) -> Unit)

/** A registered test class `object` that also generates tests once registries are filled. */
interface GameTestGenerator {
    fun tests(): List<DynamicTest>
}

/**
 * Registers the [GameTest] functions and generated tests of the mod's test classes selected by [GameTestSelection].
 * Test classes are found in the mod's scan data, so no other code refers to them and the jar can leave them out.
 * Every test runs through one test function that looks the test up by its instance id.
 */
object GameTests {
    private val tests = HashMap<Identifier, (GameTestHelper) -> Unit>()
    private val dispatch = ResourceKey.create(Registries.TEST_FUNCTION, Foundation.id("dispatch"))

    fun register(modBus: IEventBus) {
        val functions = DeferredRegister.create(Registries.TEST_FUNCTION, Foundation.ID)
        functions.register(dispatch.identifier().path) { -> Consumer<GameTestHelper> { helper -> tests.getValue(helper.testInfo.id())(helper) } }
        functions.register(modBus)
        modBus.addListener { event: RegisterGameTestsEvent ->
            val environments = HashMap<String, Holder<TestEnvironmentDefinition<*>>>()
            testClasses().filter(GameTestSelection::accepts).flatMap(::cases).forEach { test ->
                val batch = test.batch.ifEmpty { "default" }
                val environment = environments.getOrPut(batch) { event.registerEnvironment(Foundation.id(batch), TestEnvironmentDefinition.AllOf(listOf())) }
                val id = Foundation.id(test.name)
                tests[id] = test.run
                val data = TestData(
                    environment, Level.OVERWORLD, Foundation.id(CoreGameTests.EMPTY), test.timeoutTicks, 0, true,
                    Rotation.NONE, false, 1, 1, test.skyAccess, 0,
                )
                event.registerTest(id, FunctionGameTestInstance(dispatch, data))
            }
        }
    }

    private fun testClasses(): List<Class<*>> {
        val scan = ModList.get().getModFileById(Foundation.ID).file.scanResult
        val annotated = scan.getAnnotatedBy(GameTest::class.java, ElementType.METHOD).map { it.clazz() }.toList()
        val generators = scan.classes.filter { Type.getType(GameTestGenerator::class.java) in it.interfaces() }.map { it.clazz() }
        return (annotated + generators).map { it.className }.distinct().sorted().map { Class.forName(it) }
    }

    private fun cases(type: Class<*>): List<DynamicTest> = type.declaredMethods.mapNotNull { method ->
        method.getAnnotation(GameTest::class.java)?.let { test ->
            DynamicTest("${type.simpleName}.${method.name}".lowercase(), test.batch, test.timeoutTicks, test.skyAccess) { helper ->
                try {
                    method.invoke(null, helper)
                } catch (e: InvocationTargetException) {
                    throw e.targetException
                }
            }
        }
    } + (type.kotlin.objectInstance as? GameTestGenerator)?.tests().orEmpty()
}
