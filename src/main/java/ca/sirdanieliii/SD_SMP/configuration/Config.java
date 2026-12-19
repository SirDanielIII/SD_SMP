package ca.sirdanieliii.SD_SMP.configuration;

import org.bukkit.configuration.file.FileConfiguration;

import java.io.File;

public interface Config {
    /**
     * @return true only if the YAML file was saved
     */
    boolean save();

    /**
     * Reloads the file
     */
    void reload();

    /**
     * Returns the File
     *
     * @return the class' File object
     */
    File getFile();

    /**
     * Returns the FileConfiguration
     *
     * @return the class' FileConfiguration object
     */
    FileConfiguration getConfig();

    /**
     * Returns the config file's version number
     *
     * @return integer
     */
    int getVersion();

    /**
     * Deletes a key in the YAML file
     *
     * @param path location of the key to delete
     */
    void deleteKey(String path);

    /**
     * Delete the file
     *
     * @return true if file was successfully deleted, false otherwise
     */
    boolean delete();

    /**
     * Apply all pending version steps and fill missing defaults.
     */
    boolean update();
}
