package pl.skidam.automodpack_core.loader;

import java.nio.file.Path;
import java.util.Collection;

public interface LoaderService {

    enum ModPlatform { FABRIC, QUILT, FORGE, NEOFORGE }
    enum EnvironmentType { CLIENT, SERVER, UNIVERSAL }
    
    class Mod {
        private final String modID;
        private final Collection<String> providesIDs;
        private final String modVersion;
        private final Path modPath;
        private final EnvironmentType environmentType;
        private final Collection<String> dependencies;

        public Mod(String modID, Collection<String> providesIDs, String modVersion, Path modPath, EnvironmentType environmentType, Collection<String> dependencies) {
            this.modID = modID;
            this.providesIDs = providesIDs;
            this.modVersion = modVersion;
            this.modPath = modPath;
            this.environmentType = environmentType;
            this.dependencies = dependencies;
        }

        public String modID() { return modID; }
        public Collection<String> providesIDs() { return providesIDs; }
        public String modVersion() { return modVersion; }
        public Path modPath() { return modPath; }
        public EnvironmentType environmentType() { return environmentType; }
        public Collection<String> dependencies() { return dependencies; }
    }

    ModPlatform getPlatformType();
    Collection<Mod> getModList();
    Mod getMod(String modId);
    Mod getMod(Path file);
    boolean isModLoaded(String modId);
    String getLoaderVersion();
    EnvironmentType getEnvironmentType();
    boolean isDevelopmentEnvironment();

    // TODO merge all of these methods into 2 methods one getting modId and one getting file path, both returning optional of Mod object
    Path getModPath(String modId);
    String getModVersion(String modId);
    String getModVersion(Path file);
    EnvironmentType getModEnvironment(String modId);
    EnvironmentType getModEnvironmentFromNotLoadedJar(Path file);
    String getModIdFromNotLoadedJar(Path file);
}
