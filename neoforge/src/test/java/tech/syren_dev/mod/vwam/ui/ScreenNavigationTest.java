package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.lib.slml.CustomScreen;
import tech.syren_dev.lib.slml.builder.UIBuilder;
import tech.syren_dev.lib.slml.builder.events.MouseEvent;
import tech.syren_dev.lib.slml.builder.xml.XMLLayoutParser;
import tech.syren_dev.lib.slml.elements.base.BaseUIElement;
import tech.syren_dev.mod.vwam.data.ProfessionTrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonObject;
import org.junit.Test;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class ScreenNavigationTest {
    private UIBuilder layout(String name) throws Exception {
        UIBuilder builder = new UIBuilder(null, new XMLLayoutParser());
        try (var stream = getClass().getResourceAsStream("/data/vwam/ui/" + name + ".xml")) {
            assertNotNull(stream);
            assertTrue(builder.loadFromXml(new XMLLayoutParser().parseXmlStreamToElement(stream), 427, 240, 1));
        }
        return builder;
    }

    private void field(Object target, Class<?> owner, String name, Object value) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private void bind(Object screen, Class<?> owner, String name, UIBuilder builder) throws Exception {
        Method method = owner.getDeclaredMethod(name, UIBuilder.class);
        method.setAccessible(true);
        method.invoke(screen, builder);
    }

    private void click(UIBuilder builder, String id) {
        BaseUIElement button = (BaseUIElement) builder.getElementById(id);
        assertNotNull(button);
        int[] position = position(builder.getRootContainer(), button, 0, 0);
        assertNotNull(position);
        assertTrue(builder.onMouseEvent(new MouseEvent("click", position[0] + button.getWidth() / 2, position[1] + button.getHeight() / 2, 0)));
    }

    private int[] position(BaseUIElement element, BaseUIElement target, int x, int y) {
        x += element.getX();
        y += element.getY();
        if (element == target) return new int[]{x, y};
        for (BaseUIElement child : element.getChildren()) {
            int[] found = position(child, target, x, y);
            if (found != null) return found;
        }
        return null;
    }

    @Test
    public void tradeCloseRoleInvokesScreenCloseAtRenderedPosition() throws Exception {
        UIBuilder builder = layout("villager_trade_screen");
        CustomScreen screen = mock(CustomScreen.class, withSettings().mockMaker("mock-maker-subclass"));
        field(screen, CustomScreen.class, "uiBuilder", builder);
        Method setup = CustomScreen.class.getDeclaredMethod("setupEventHandlers");
        setup.setAccessible(true);
        setup.invoke(screen);
        click(builder, "close_button");
        verify(screen).onClose();
    }

    @Test
    public void servicesOpensForEmptyProfessionAndRebuiltDialog() throws Exception {
        Minecraft minecraft = mock(Minecraft.class, withSettings().mockMaker("mock-maker-subclass"));
        ProfessionTrade profession = new ProfessionTrade(ResourceLocation.withDefaultNamespace("cleric"), 1,
                new ProfessionTrade.Trade[0], new ProfessionTrade.ServiceOption[0]);
        VillagerInteractionDialog screen = mock(VillagerInteractionDialog.class,
                withSettings().mockMaker("mock-maker-subclass").defaultAnswer(CALLS_REAL_METHODS));
        VillagerServicesScreen services = mock(VillagerServicesScreen.class, withSettings().mockMaker("mock-maker-subclass"));
        doReturn(services).when(screen).createServicesScreen();
        field(screen, VillagerInteractionDialog.class, "professionTrade", profession);
        field(screen, Screen.class, "minecraft", minecraft);
        for (int i = 0; i < 2; i++) {
            UIBuilder builder = layout("villager_interaction_dialog");
            bind(screen, VillagerInteractionDialog.class, "setupButtonHandlers", builder);
            click(builder, "services_button");
        }
        field(screen, VillagerInteractionDialog.class, "professionTrade", null);
        UIBuilder missingProfession = layout("villager_interaction_dialog");
        bind(screen, VillagerInteractionDialog.class, "setupButtonHandlers", missingProfession);
        click(missingProfession, "services_button");
        field(screen, VillagerInteractionDialog.class, "professionTrade", new ProfessionTrade(
                ResourceLocation.withDefaultNamespace("cleric"), 1, new ProfessionTrade.Trade[0],
                new ProfessionTrade.ServiceOption[]{new ProfessionTrade.ServiceOption("healing", 5, 1, 0.0, 1, 5, new JsonObject())}));
        UIBuilder withServices = layout("villager_interaction_dialog");
        bind(screen, VillagerInteractionDialog.class, "setupButtonHandlers", withServices);
        click(withServices, "services_button");
        verify(minecraft, times(4)).setScreen(services);
    }

    @Test
    public void emptyServicesDefinesDatasourceAndVisibleStatus() throws Exception {
        VillagerServicesScreen screen = mock(VillagerServicesScreen.class,
                withSettings().mockMaker("mock-maker-subclass").defaultAnswer(CALLS_REAL_METHODS));
        java.util.Map<String, String> placeholders = new java.util.HashMap<>();
        field(screen, CustomScreen.class, "placeholders", placeholders);
        UIBuilder builder = new UIBuilder(null, new XMLLayoutParser());
        bind(screen, VillagerServicesScreen.class, "populateServices", builder);
        assertNotNull(builder.getDatasource("available_services"));
        assertEquals(0, builder.getDatasource("available_services").size());
        assertEquals("No services available", placeholders.get("status_message"));
    }
}
