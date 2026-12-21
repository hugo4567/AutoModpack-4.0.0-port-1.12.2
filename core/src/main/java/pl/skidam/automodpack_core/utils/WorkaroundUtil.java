package pl.skidam.automodpack_core.utils;

import pl.skidam.automodpack_core.GlobalVariables;
import pl.skidam.automodpack_core.config.Jsons;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.Set;

public class WorkaroundUtil {

    public Set<String> getWorkaroundMods(Jsons.ModpackContent modpackContent) {
        Set<String> workaroundMods = new HashSet<>();

        for (Jsons.ModpackContentItem item : modpackContent.list) {
            if (item.file.startsWith("/mods/")) {
                Path modPath = Paths.get(GlobalVariables.config.selectedModpackDir, item.file);
                String modId = FileInspection.getModID(modPath);
                if (modId != null) {
                    workaroundMods.add(modId);
                }
            }
        }

        return workaroundMods;
    }
}
