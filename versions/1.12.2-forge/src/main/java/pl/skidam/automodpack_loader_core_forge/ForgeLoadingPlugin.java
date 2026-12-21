package pl.skidam.automodpack_loader_core_forge;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import pl.skidam.automodpack_loader_core_forge.preload.Preload;

/**
 * Plugin de chargement principal pour AutoModpack sur Forge 1.12.2
 */
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.Name("AutoModpack")
@IFMLLoadingPlugin.SortingIndex(1001)
public class ForgeLoadingPlugin implements IFMLLoadingPlugin {

    private static final Logger LOGGER = LogManager.getLogger("AutoModpack");

    @Override
    public String[] getASMTransformerClass() {
        return new String[] {
                ClientConnectionTransformer.class.getName(),
                pl.skidam.automodpack_loader_core_forge.server.HandshakeTransformer.class.getName()
        };
    }

    @Override
    public String getModContainerClass() {
        return null;
    }

    @Override
    public String getSetupClass() {
        return null;
    }

    @Override
    public void injectData(Map<String, Object> data) {
        boolean isDeobfuscatedEnvironment = (Boolean) data.getOrDefault("runtimeDeobfuscationEnabled", false);
        LOGGER.info("AutoModpack Forge 1.12.2 loading plugin initialized in " +
                (isDeobfuscatedEnvironment ? "development" : "production") + " environment");
        if (ForgeSide.isClient()) {
            Preload.init();
        } else {
            LOGGER.info("Skipping client modpack preload on dedicated server");
        }
    }

    @Override
    public String getAccessTransformerClass() {
        return null;
    }
}
