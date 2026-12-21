package pl.skidam.automodpack_loader_core_forge;

import net.minecraftforge.fml.relauncher.FMLLaunchHandler;
import net.minecraftforge.fml.relauncher.Side;

public final class ForgeSide {

    private ForgeSide() {
    }

    public static Side getSide() {
        return FMLLaunchHandler.side();
    }

    public static boolean isClient() {
        return isClient(getSide());
    }

    public static boolean isClient(Side side) {
        return side == Side.CLIENT;
    }
}