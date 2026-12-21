package pl.skidam.automodpack_loader_core_forge;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import pl.skidam.automodpack_loader_core_forge.client.ServerModpackSyncManager;
import pl.skidam.automodpack_loader_core_forge.screen.ScreenManager;

@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {

    @Override
    public void showErrorScreen(String title, String message) {
        ScreenManager.showErrorScreen(title, message);
    }

    @Override
    public void showSuccessScreen(String title, String message) {
        ScreenManager.showSuccessScreen(title, message);
    }

    @Override
    public void registerConnectionListener() {
        FMLCommonHandler.instance().bus().register(ServerModpackSyncManager.getInstance());
    }
}