package pl.skidam.automodpack_loader_core_forge;

import net.minecraftforge.fml.relauncher.Side;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ForgeSideTest {

    @Test
    public void clientActionsAreLimitedToTheClientSide() {
        assertTrue(ForgeSide.isClient(Side.CLIENT));
        assertFalse(ForgeSide.isClient(Side.SERVER));
        assertFalse(ForgeSide.isClient(null));
    }

    @Test
    public void sideCanBeCheckedBeforeCommonHandlerInitialization() {
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> {
            ForgeSide.isClient();
        });
    }
}