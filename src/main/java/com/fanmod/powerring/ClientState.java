package com.fanmod.powerring;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** То, что клиент знает о кольцах игроков. */
public final class ClientState {
    public static final Map<UUID, Network.StateMessage> PLAYERS = new HashMap<>();
}
