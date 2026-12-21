package pl.skidam.automodpack_core.utils;

import pl.skidam.automodpack_core.loader.LoaderService;

import java.util.Arrays;
import java.util.List;

public class MmcPackMagic {

    public static final List<String> FABRIC_LOADER_UID = Arrays.asList("net.fabricmc.fabric-loader");
    public static final List<String> QUILT_LOADER_UID = Arrays.asList("org.quiltmc.quilt-loader");
    public static final List<String> FORGE_LOADER_UID = Arrays.asList("net.minecraftforge");
    public static final List<String> NEOFORGE_LOADER_UID = Arrays.asList("net.neoforged");

    public static LoaderService.ModPlatform getLoaderType(String loaderUID) {
        if (FABRIC_LOADER_UID.contains(loaderUID)) {
            return LoaderService.ModPlatform.FABRIC;
        } else if (QUILT_LOADER_UID.contains(loaderUID)) {
            return LoaderService.ModPlatform.QUILT;
        } else if (FORGE_LOADER_UID.contains(loaderUID)) {
            return LoaderService.ModPlatform.FORGE;
        } else if (NEOFORGE_LOADER_UID.contains(loaderUID)) {
            return LoaderService.ModPlatform.NEOFORGE;
        }
        return null;
    }
}
