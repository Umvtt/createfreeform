package dev.freeform.gametest;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.StructureUtils;
import net.minecraft.gametest.framework.TestFunction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Finds the game tests. A test is a static method with {@link GameTest} and one {@link FreeformTestHelper} parameter,
 * in a class listed here. {@code template} names a file in data/freeform/structure.
 */
@EventBusSubscriber(modid = FreeformGameTests.NAMESPACE)
public final class FreeformGameTests {
	static final String NAMESPACE = "freeform";

<<<<<<< HEAD
	private static final List<Class<?>> CLASSES = List.of(
		TestHelperTests.class,
		CoreMotionTests.class,
		MovementTests.class,
		TurnTests.class,
		RiderTests.class,
		SafetyTests.class);
=======
	private static final List<Class<?>> CLASSES = List.of(TestHelperTests.class, CoreMotionTests.class,
		FeatureTests.class);
>>>>>>> origin/main

	private FreeformGameTests() {}

	@SubscribeEvent
	public static void registerTests(RegisterGameTestsEvent event) {
		TestResultFile.install();
		event.register(FreeformGameTests.class);
	}

	@GameTestGenerator
	public static Collection<TestFunction> generateTests() {
		List<Class<?>> classes = RestartTests.phase() != 0 ? List.of(RestartTests.class)
			: LoadTests.wanted() ? List.of(LoadTests.class) : CLASSES;
		List<TestFunction> tests = new ArrayList<>();
		for (Class<?> owner : classes)
			for (Method method : owner.getDeclaredMethods())
				if (method.isAnnotationPresent(GameTest.class) && RestartTests.belongsToPhase(method))
					tests.add(toTest(owner, method));
		tests.sort(Comparator.comparing(TestFunction::testName));
		return tests;
	}

	private static TestFunction toTest(Class<?> owner, Method method) {
		GameTest test = method.getAnnotation(GameTest.class);
		String name = owner.getSimpleName() + "." + method.getName();
		if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 1
			|| method.getParameterTypes()[0] != FreeformTestHelper.class)
			throw new IllegalArgumentException(name + " must be static and take one FreeformTestHelper");
		method.setAccessible(true);
		return new TestFunction(test.batch(), name, NAMESPACE + ":" + test.template(),
			StructureUtils.getRotationForRotationSteps(test.rotationSteps()), test.timeoutTicks(), test.setupTicks(),
			test.required(), test.manualOnly(), test.attempts(), test.requiredSuccesses(), test.skyAccess(), helper -> {
				try {
					method.invoke(null, new FreeformTestHelper(helper.testInfo));
				} catch (InvocationTargetException e) {
					// The test's own exception, so that the report shows its message.
					if (e.getCause() instanceof RuntimeException cause)
						throw cause;
					throw new RuntimeException(e.getCause());
				} catch (IllegalAccessException e) {
					throw new RuntimeException(e);
				}
			});
	}
}
