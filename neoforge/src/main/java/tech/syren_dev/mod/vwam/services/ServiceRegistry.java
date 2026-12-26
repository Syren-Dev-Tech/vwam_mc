package tech.syren_dev.mod.vwam.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Registry for all available villager services.
 * 
 * Services are registered once at startup and can be retrieved by ID.
 */
public class ServiceRegistry {
    private static final Logger LOGGER = LoggerFactory.getLogger("VWaM:ServiceRegistry");
    private static ServiceRegistry INSTANCE;
    
    private final Map<String, Service> services = new HashMap<>();
    
    private ServiceRegistry() {}
    
    public static synchronized ServiceRegistry getInstance() {
        if (INSTANCE == null) {
            INSTANCE = new ServiceRegistry();
            INSTANCE.registerBuiltInServices();
        }
        return INSTANCE;
    }
    
    /**
     * Register all built-in services
     */
    private void registerBuiltInServices() {
        LOGGER.info("Registering built-in services...");
        
        // Core repair services
        for (String id : new String[] {"armor_repair", "bow_repair", "tool_repair", "weapon_repair",
                "healing", "remove_effects", "fishing", "book_exchange"}) {
            register(new WorkshopService(id));
        }
        
        // Additional services can be added as needed
        LOGGER.info("Registered {} services", services.size());
    }
    
    /**
     * Register a service
     */
    public void register(Service service) {
        String id = service.getId();
        if (services.containsKey(id)) {
            LOGGER.warn("Service {} already registered, skipping", id);
            return;
        }
        services.put(id, service);
        LOGGER.debug("Registered service: {}", id);
    }
    
    /**
     * Get a service by ID
     */
    public Optional<Service> getService(String id) {
        return Optional.ofNullable(services.get(id));
    }
    
    /**
     * Check if a service is registered
     */
    public boolean hasService(String id) {
        return services.containsKey(id);
    }
    
    /**
     * Get all registered service IDs
     */
    public java.util.Set<String> getAllServiceIds() {
        return new java.util.HashSet<>(services.keySet());
    }
    
    /**
     * Get all registered services
     */
    public java.util.Collection<Service> getAllServices() {
        return new java.util.ArrayList<>(services.values());
    }
}
