package com.uhdboost.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.uhdboost.UHDBoost;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * JSON configuration for UHD-Boost.
 *
 * <p>The file lives at {@code config/uhdboost.json}. Missing fields fall back to the Java
 * defaults, so older or hand-edited files keep working. All values are clamped by
 * {@link #sanitize()} after load. The defaults are tuned for an Intel UHD 620 with 8 GB RAM.
 *
 * <p>Reading the fields directly (for example {@code UHDBoostConfig.get().resolution.scale})
 * is cheap and safe on the render thread. Call {@link #save()} after changing them.
 */
public final class UHDBoostConfig {

	public static final String FILE_NAME = "uhdboost.json";
	public static final float MIN_SCALE = 0.50F;
	public static final float MAX_SCALE = 1.00F;
	public static final float DEFAULT_SCALE = 0.70F;

	private static final Gson GSON = new GsonBuilder()
			.setPrettyPrinting()
			.disableHtmlEscaping()
			.create();

	private static volatile UHDBoostConfig instance;

	/** Global master switch. When false every module is a no-op. */
	public boolean enabled = true;

	/** Small debug HUD overlay in the top-left corner. Off by default. */
	public boolean debugHud = false;

	public ResolutionSettings resolution = new ResolutionSettings();
	public FoliageSettings foliage = new FoliageSettings();
	public OcclusionSettings occlusion = new OcclusionSettings();
	public EntitySettings entities = new EntitySettings();
	public GlSettings gl = new GlSettings();

	/** Path of the file this config was loaded from. Not part of the JSON. */
	private transient Path file;

	private UHDBoostConfig() {
	}

	// ------------------------------------------------------------------
	// Presets
	// ------------------------------------------------------------------

	/**
	 * Presets cycled by F8: DEFAULT (0.70) -> BALANCED (0.80) -> ULTRA (0.65) -> OFF -> DEFAULT.
	 * CUSTOM is only reported by {@link #currentPreset()} when the scale was edited by hand.
	 */
	public enum Preset {
		DEFAULT("default", "Default (0.70)", true, 0.70F),
		BALANCED("balanced", "Balanced (0.80)", true, 0.80F),
		ULTRA("ultra", "Ultra (0.65)", true, 0.65F),
		OFF("off", "Off", false, 1.00F),
		CUSTOM("custom", "Custom", true, -1.0F);

		public final String id;
		public final String displayName;
		public final boolean enabled;
		/** Render scale for this preset, or a negative value for {@link #CUSTOM}. */
		public final float scale;

		Preset(String id, String displayName, boolean enabled, float scale) {
			this.id = id;
			this.displayName = displayName;
			this.enabled = enabled;
			this.scale = scale;
		}
	}

	// ------------------------------------------------------------------
	// Settings groups
	// ------------------------------------------------------------------

	public static final class ResolutionSettings {
		/** Size of the 3D world render target relative to the native window (0.50 - 1.00). */
		public float scale = DEFAULT_SCALE;
	}

	public static final class FoliageSettings {
		public boolean enabled = true;
		/** Force fast leaves (cull internal faces) regardless of the graphics setting. */
		public boolean fastLeaves = true;
		/** Distance in blocks beyond which decorative cutout blocks skip quad submission. 0 disables. */
		public float cutoutDistance = 28.0F;
		/** Animated block textures beyond this radius are throttled. 0 disables. */
		public float animatedTextureRadius = 16.0F;
	}

	public static final class OcclusionSettings {
		public boolean enabled = true;
		/** Culling only starts beyond this radius in chunks. */
		public int radiusChunks = 4;
		/** Skip chunk sections that are fully below the surface while the player is above ground. */
		public boolean skipUnderground = true;
		/** Skip chunk sections hidden behind several solid opaque layers. */
		public boolean skipOccluded = true;
		/** Number of solid opaque layers a section must be behind to be skipped. */
		public int minSolidLayers = 3;
		/**
		 * Risky extra culling (treats sections under a single solid layer and deep caves as hidden).
		 * Off by default because it can show holes at steep angles.
		 */
		public boolean aggressive = false;
	}

	public static final class EntitySettings {
		public boolean enabled = true;
		/** Hard cap on rendered particles. 0 means unlimited. */
		public int maxParticles = 120;
		/** Skip low-priority ambient particles (falling leaves, spores) when FPS is low. */
		public boolean skipAmbientParticles = true;
		public int ambientFpsThreshold = 60;
		/** Disable entity ground shadows (the round shadow blobs under mobs). */
		public boolean disableEntityShadows = true;
		/** Render-distance cull for passive and decorative entities, in blocks. 0 disables. */
		public float cullDistance = 32.0F;
		public boolean cullPassive = true;
		/** Item frames, armor stands, paintings and other decorative entities. */
		public boolean cullDecoration = true;
		/** Block entities such as signs, chests and banners. */
		public boolean cullBlockEntities = true;
	}

	public static final class GlSettings {
		public boolean enabled = true;
		/** Skip redundant OpenGL state changes. */
		public boolean stateCache = true;
		/** Prefer code paths that avoid slow Intel Windows driver translations. */
		public boolean intelSafePaths = true;
	}

	// ------------------------------------------------------------------
	// Loading and saving
	// ------------------------------------------------------------------

	public static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
	}

	/** Returns the shared config, loading it from disk on first use. */
	public static UHDBoostConfig get() {
		UHDBoostConfig current = instance;
		if (current == null) {
			synchronized (UHDBoostConfig.class) {
				current = instance;
				if (current == null) {
					current = load();
				}
			}
		}
		return current;
	}

	/** Reads {@code config/uhdboost.json}. Creates or repairs the file when needed. */
	public static synchronized UHDBoostConfig load() {
		Path path = configPath();
		UHDBoostConfig loaded = null;
		boolean needsSave = !Files.exists(path);

		if (!needsSave) {
			try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				loaded = GSON.fromJson(reader, UHDBoostConfig.class);
				if (loaded == null) {
					needsSave = true;
				}
			} catch (Exception e) {
				UHDBoost.LOGGER.warn("Could not read {}. A default config will be used and the old file is kept as {}.", path, FILE_NAME + ".broken", e);
				backupBroken(path);
				loaded = null;
				needsSave = true;
			}
		}

		if (loaded == null) {
			loaded = new UHDBoostConfig();
		}
		loaded.file = path;
		loaded.sanitize();
		instance = loaded;

		if (needsSave) {
			loaded.save();
		}
		return loaded;
	}

	/** Reloads the config from disk and returns the new shared instance. */
	public static synchronized UHDBoostConfig reload() {
		return load();
	}

	/** Writes the config to {@code config/uhdboost.json}. Errors are logged, never thrown. */
	public synchronized void save() {
		Path path = this.file != null ? this.file : configPath();
		try {
			Path dir = path.getParent();
			if (dir != null) {
				Files.createDirectories(dir);
			}
			Path tmp = path.resolveSibling(FILE_NAME + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(this, writer);
			}
			try {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (Exception e) {
			UHDBoost.LOGGER.warn("Could not save UHD-Boost config to {}.", path, e);
		}
	}

	private static void backupBroken(Path path) {
		try {
			Files.copy(path, path.resolveSibling(FILE_NAME + ".broken"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			UHDBoost.LOGGER.warn("Could not back up broken config {}.", path, e);
		}
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	/** Clamps every value into its valid range and replaces null sections with defaults. */
	public void sanitize() {
		if (resolution == null) {
			resolution = new ResolutionSettings();
		}
		if (foliage == null) {
			foliage = new FoliageSettings();
		}
		if (occlusion == null) {
			occlusion = new OcclusionSettings();
		}
		if (entities == null) {
			entities = new EntitySettings();
		}
		if (gl == null) {
			gl = new GlSettings();
		}

		resolution.scale = clamp(resolution.scale, MIN_SCALE, MAX_SCALE, DEFAULT_SCALE);

		foliage.cutoutDistance = clamp(foliage.cutoutDistance, 0.0F, 128.0F, 28.0F);
		foliage.animatedTextureRadius = clamp(foliage.animatedTextureRadius, 0.0F, 64.0F, 16.0F);

		occlusion.radiusChunks = clamp(occlusion.radiusChunks, 1, 16, 4);
		occlusion.minSolidLayers = clamp(occlusion.minSolidLayers, 1, 8, 3);

		entities.maxParticles = clamp(entities.maxParticles, 0, 8192, 120);
		entities.ambientFpsThreshold = clamp(entities.ambientFpsThreshold, 10, 240, 60);
		entities.cullDistance = clamp(entities.cullDistance, 0.0F, 128.0F, 32.0F);
	}

	/** Scale that the renderer must use right now: 1.0 while the mod is disabled. */
	public float effectiveScale() {
		return enabled ? resolution.scale : 1.0F;
	}

	/** Preset that matches the current enabled flag and scale. */
	public Preset currentPreset() {
		if (!enabled) {
			return Preset.OFF;
		}
		for (Preset preset : new Preset[]{Preset.DEFAULT, Preset.BALANCED, Preset.ULTRA}) {
			if (Math.abs(resolution.scale - preset.scale) < 0.0005F) {
				return preset;
			}
		}
		return Preset.CUSTOM;
	}

	/** Applies a preset and saves the config. CUSTOM and null are ignored. */
	public void applyPreset(Preset preset) {
		if (preset == null || preset == Preset.CUSTOM) {
			return;
		}
		enabled = preset.enabled;
		resolution.scale = preset.scale;
		save();
	}

	/**
	 * Steps to the next preset in the F8 order:
	 * DEFAULT -> BALANCED -> ULTRA -> OFF -> DEFAULT. Saves the config.
	 */
	public Preset cyclePreset() {
		Preset next = switch (currentPreset()) {
			case DEFAULT -> Preset.BALANCED;
			case BALANCED -> Preset.ULTRA;
			case ULTRA -> Preset.OFF;
			case OFF, CUSTOM -> Preset.DEFAULT;
		};
		applyPreset(next);
		return next;
	}

	public Path filePath() {
		return file != null ? file : configPath();
	}

	private static float clamp(float value, float min, float max, float fallback) {
		if (Float.isNaN(value) || Float.isInfinite(value)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, value));
	}

	private static int clamp(int value, int min, int max, int fallback) {
		if (value < min) {
			return value == 0 ? fallback : min;
		}
		return Math.min(value, max);
	}
}
