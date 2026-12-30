package tech.syren_dev.mod.vwam.network;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Full snapshot of SLML XML layouts from server datapacks.
 */
public class SyncUILayoutsPacket implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("vwam", "sync_ui_layouts");
    public static final Type<SyncUILayoutsPacket> TYPE = new Type<>(ID);

    public final Map<ResourceLocation, String> layouts;

    public SyncUILayoutsPacket(Map<ResourceLocation, String> layouts) {
        this.layouts = Collections.unmodifiableMap(new HashMap<>(layouts));
    }

    @Override
    public Type<SyncUILayoutsPacket> type() {
        return TYPE;
    }
}
