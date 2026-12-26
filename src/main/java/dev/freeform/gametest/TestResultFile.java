package dev.freeform.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

import com.google.gson.JsonObject;

import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRegistry;
import net.minecraft.gametest.framework.GlobalTestReporter;
import net.minecraft.gametest.framework.LogTestReporter;
import net.minecraft.gametest.framework.TestReporter;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.gametest.GameTestHooks;

/**
 * Writes one JSON line for each result to gametest-results.jsonl in the run folder; tools/ci_summary.py reads it.
 * The normal log lines stay as they are.
 */
final class TestResultFile implements TestReporter {
	private static final Path FILE = Path.of("gametest-results.jsonl");

	private final TestReporter log = new LogTestReporter();

	static void install() {
		if (!GameTestHooks.isGametestServer())
			return;
		try {
			Files.deleteIfExists(FILE);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		TestResultFile reporter = new TestResultFile();
		GlobalTestReporter.replaceWith(reporter);
		NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> {
			JsonObject line = line("start");
			line.addProperty("expected", GameTestRegistry.getAllTestFunctions()
				.stream()
				.filter(test -> !test.manualOnly())
				.count());
			write(line);
		});
	}

	@Override
	public void onTestFailed(GameTestInfo test) {
		log.onTestFailed(test);
		write(result(test, false));
	}

	@Override
	public void onTestSuccess(GameTestInfo test) {
		log.onTestSuccess(test);
		write(result(test, true));
	}

	@Override
	public void finish() {
		log.finish();
		write(line("finish"));
	}

	private static JsonObject result(GameTestInfo test, boolean passed) {
		JsonObject line = line("test");
		line.addProperty("name", test.getTestName());
		line.addProperty("passed", passed);
		line.addProperty("required", test.isRequired());
		line.addProperty("ms", test.getRunTime());
		Throwable error = test.getError();
		if (!passed && error != null)
			line.addProperty("error", error.getMessage() == null ? error.toString() : error.getMessage());
		return line;
	}

	/** For tests that don't run as game tests, like those of the client. */
	static void begin(int expected) {
		try {
			Files.deleteIfExists(FILE);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		JsonObject line = line("start");
		line.addProperty("expected", expected);
		write(line);
	}

	/** @param error null if it passed */
	static void result(String name, String error) {
		JsonObject line = line("test");
		line.addProperty("name", name);
		line.addProperty("passed", error == null);
		line.addProperty("required", true);
		if (error != null)
			line.addProperty("error", error);
		write(line);
	}

	static void end() {
		write(line("finish"));
	}

	/** A measurement for the result page. */
	static void note(String text) {
		JsonObject line = line("note");
		line.addProperty("text", text);
		write(line);
	}

	private static JsonObject line(String event) {
		JsonObject line = new JsonObject();
		line.addProperty("event", event);
		return line;
	}

	private static void write(JsonObject line) {
		try {
			// Opened again for each line, so a crash loses nothing.
			Files.writeString(FILE, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
