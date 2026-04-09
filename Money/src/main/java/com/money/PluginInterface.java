package com.money;

import java.io.File;
import java.util.logging.Logger;

public interface PluginInterface {
    File getDataFolder();
    Logger getLogger();
}
