/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.config;

/**
 * Bridge interface for server-to-client synchronization of server configs.
 * Wired to the custom payload networking subsystem in P2-NET.
 */
public interface ConfigSyncBridge
{
    byte[] serializeSynced();

    void applySynced(byte[] payload);
}
