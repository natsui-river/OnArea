package ohiro.nest.onarea.platform;

import ohiro.nest.onarea.core.ConfigNode;

import java.io.File;
import java.io.IOException;

public interface ConfigFile extends ConfigNode {
    void save(File file) throws IOException;
}
