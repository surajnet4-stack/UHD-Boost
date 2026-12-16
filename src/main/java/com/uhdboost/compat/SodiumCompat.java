package com.uhdboost.compat;

import com.uhdboost.UHDBoost;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runtime Sodium detection and fail-soft helper.
 *
 * <p>Sodium is an optional {@code compileOnly} dependency. This class never touches Sodium
 * classes directly except for an optional, guarded {@code Class.forName} probe. Every hook
 * that changes behaviour when Sodium is installed asks this class first. Every risky call
 * can be wrapped in {@link #runSafely(String, BooleanSupplier)}, which logs one warning per
 * hook and keeps the game running.
 */
public final class SodiumCompat {

	public static final String SODIUM_ID = "sodium";

	/** Client entrypoint of Sodium 0.9.x for Minecraft 26.3. Probed by name only. */
	private static final String SODIUM_ENTRYPOINT = "net.caffeinemc.mods.sodium.fabric.SodiumFabricMod";

	private static final Pattern VERSION_PATTERN = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
	private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

	private static volatile boolean initialized;
	private static volatile boolean present;
	private static volatile boolean entrypointPresent;
	private static volatile String version = "not installed";
	private static volatile int major;
	private static volatile int minor;
	private static volatile int patch;

	private SodiumCompat() {
	}

	/**
	 * Detects Sodium and logs the active render pipeline. Safe to call more than once.
	 *
	 * @return true when Sodium is loaded
	 */
	public static synchronized boolean init() {
		FabricLoader loader = FabricLoader.getInstance();
		boolean found = loader.isModLoaded(SODIUM_ID);
		present = found;
		entrypointPresent = false;
		major = 0;
		minor = 0;
		patch = 0;

		if (found) {
			Optional<ModContainer> container = loader.getModContainer(SODIUM_ID);
			version = container
					.map(mod -> mod.getMetadata().getVersion().getFriendlyString())
					.orElse("unknown");
			parseVersion(version);
			entrypointPresent = classExists(SODIUM_ENTRYPOINT);
			UHDBoost.LOGGER.info(
					"Sodium {} detected (client entrypoint {}). UHD-Boost uses its Sodium-aware hooks.",
					version, entrypointPresent ? "found" : "missing, falling back to guarded hooks");
		} else {
			version = "not installed";
			UHDBoost.LOGGER.info("Sodium not detected. UHD-Boost uses its vanilla hooks.");
		}

		initialized = true;
		return found;
	}

	private static void ensureInit() {
		if (!initialized) {
			init();
		}
	}

	// ------------------------------------------------------------------
	// State queries
	// ------------------------------------------------------------------

	/** True when the Sodium mod is loaded. */
	public static boolean isPresent() {
		ensureInit();
		return present;
	}

	/** Friendly Sodium version string, for example {@code 0.9.4+mc26.3}, or {@code not installed}. */
	public static String sodiumVersion() {
		ensureInit();
		return version;
	}

	/** True when Sodium is loaded and its known client entrypoint class exists. */
	public static boolean isEntrypointPresent() {
		ensureInit();
		return present && entrypointPresent;
	}

	/** True when the Sodium version is at least major.minor. */
	public static boolean versionAtLeast(int requiredMajor, int requiredMinor) {
		ensureInit();
		return present && (major > requiredMajor || (major == requiredMajor && minor >= requiredMinor));
	}

	public static int sodiumMajor() {
		ensureInit();
		return major;
	}

	public static int sodiumMinor() {
		ensureInit();
		return minor;
	}

	public static int sodiumPatch() {
		ensureInit();
		return patch;
	}

	/** True when the Sodium renderer replaces the vanilla terrain pipeline. */
	public static boolean useSodiumPath() {
		ensureInit();
		return present;
	}

	/** True when vanilla rendering classes are the active path. */
	public static boolean useVanillaPath() {
		return !useSodiumPath();
	}

	/** Human-readable name of the active pipeline, used in logs and the HUD. */
	public static String pipelineName() {
		ensureInit();
		return present ? "Sodium " + version : "vanilla";
	}

	/** True when a class can be loaded by the mod class loader. Never throws. */
	public static boolean classExists(String binaryName) {
		try {
			Class.forName(binaryName, false, SodiumCompat.class.getClassLoader());
			return true;
		} catch (Throwable ignored) {
			return false;
		}
	}

	// ------------------------------------------------------------------
	// Fail-soft helpers for mixins
	// ------------------------------------------------------------------

	/**
	 * Runs a hook body and turns any failure into a single warning.
	 *
	 * @param hookId short stable id such as {@code "upscale:blit"}
	 * @param action the guarded hook body
	 * @return the action result, or false when it failed
	 */
	public static boolean runSafely(String hookId, BooleanSupplier action) {
		try {
			return action.getAsBoolean();
		} catch (Throwable t) {
			softFail(hookId, t);
			return false;
		}
	}

	/** Logs a warning once per hook id and skips the hook. Never throws. */
	public static void softFail(String hookId, Throwable cause) {
		if (WARNED.add(hookId)) {
			UHDBoost.LOGGER.warn(
					"UHD-Boost skipped hook '{}' after an error. The game continues without that hook (Sodium: {}).",
					hookId, version, cause);
		}
	}

	/** Logs a warning once per hook id, for example when a target method is missing. */
	public static void softFail(String hookId, String reason) {
		if (WARNED.add(hookId)) {
			UHDBoost.LOGGER.warn(
					"UHD-Boost skipped hook '{}': {}. The game continues without that hook (Sodium: {}).",
					hookId, reason, version);
		}
	}

	/** General one-time warning helper for optional integration problems. */
	public static void warnOnce(String key, String message, Throwable cause) {
		if (WARNED.add(key)) {
			if (cause != null) {
				UHDBoost.LOGGER.warn("UHD-Boost {}: {}", key, message, cause);
			} else {
				UHDBoost.LOGGER.warn("UHD-Boost {}: {}", key, message);
			}
		}
	}

	/** Forgets all one-time warnings. Used when the pipeline changes, for example on resource reload. */
	public static void resetWarnings() {
		WARNED.clear();
	}

	private static void parseVersion(String raw) {
		Matcher matcher = VERSION_PATTERN.matcher(raw);
		if (!matcher.find()) {
			return;
		}
		try {
			major = Integer.parseInt(matcher.group(1));
			minor = Integer.parseInt(matcher.group(2));
			patch = matcher.group(3) != null ? Integer.parseInt(matcher.group(3)) : 0;
		} catch (NumberFormatException ignored) {
			major = 0;
			minor = 0;
			patch = 0;
		}
	}
}
