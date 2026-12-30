package tech.syren_dev.mod.vwam;

import tech.syren_dev.mod.vwam.client.VillagerHUDRenderer;
import tech.syren_dev.mod.vwam.command.VwamCommand;
import tech.syren_dev.mod.vwam.data.RegistryHandler;
import tech.syren_dev.mod.vwam.events.UILayoutSyncEventHandler;
import tech.syren_dev.mod.vwam.events.VillagerEvents;
import tech.syren_dev.mod.vwam.events.VillagerStockpileEventHandler;
import tech.syren_dev.mod.vwam.events.VillagerTradeEventHandler;
import tech.syren_dev.mod.vwam.events.VillagePersistenceEventHandler;
import tech.syren_dev.mod.vwam.network.NetworkHandler;
import tech.syren_dev.mod.vwam.villager.VillagerRoutineEventHandler;
import tech.syren_dev.mod.vwam.villager.VillagerWorkScheduler;
import tech.syren_dev.mod.vwam.village.ReputationEventHandler;
import tech.syren_dev.mod.vwam.workshop.WorkshopVisualizationManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(VillagerWorkshops.MODID)
public class VillagerWorkshops {
    public static final String MODID = "vwam";
    private static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public VillagerWorkshops(IEventBus modEventBus) {
        LOGGER.debug("Initializing Villager Workshops!");

        // Register network packets
        modEventBus.addListener(NetworkHandler::register);

        // Register server-side event handlers
        NeoForge.EVENT_BUS.register(new VillagerEvents());
        NeoForge.EVENT_BUS.register(new VwamCommand());
        NeoForge.EVENT_BUS.register(new VillagerRoutineEventHandler());
        NeoForge.EVENT_BUS.register(new VillagerWorkScheduler());
        NeoForge.EVENT_BUS.register(new VillagerStockpileEventHandler());
        NeoForge.EVENT_BUS.register(new VillagerTradeEventHandler());
        NeoForge.EVENT_BUS.register(new ReputationEventHandler());
        NeoForge.EVENT_BUS.register(new VillagePersistenceEventHandler());
        NeoForge.EVENT_BUS.register(new UILayoutSyncEventHandler());
        NeoForge.EVENT_BUS.register(new WorkshopVisualizationManager());
        NeoForge.EVENT_BUS.register(this);

        // Register client-side events through mod bus
        modEventBus.addListener(this::setupClient);
    }

    /**
     * Setup client-side event handlers This is called during mod load time
     */
    private void setupClient(FMLClientSetupEvent event) {
        LOGGER.debug("Setting up client-side event handlers");
        NeoForge.EVENT_BUS.register(new VillagerHUDRenderer());
    }

    /**
     * Load custom professions and workstations when server starts
     */
    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        if (event.getServer() != null) {
            LOGGER.debug("Server started, loading custom professions and workstations...");
            RegistryHandler.getInstance().loadDataPacks(event.getServer().getResourceManager());
        }
    }
}
