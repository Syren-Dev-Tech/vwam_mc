package tech.syren_dev.mod.vwam.ui;

import tech.syren_dev.lib.slml.builder.UIBuilder;
import tech.syren_dev.lib.slml.builder.xml.XMLAwareLayoutLoader;
import tech.syren_dev.lib.slml.elements.base.BaseUIElement;
import tech.syren_dev.lib.slml.elements.base.UIElement;
import tech.syren_dev.mod.vwam.TestBootstrap;
import net.minecraft.resources.ResourceLocation;
import org.junit.BeforeClass;
import org.junit.Test;
import org.w3c.dom.Element;

import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

/**
 * Tests for SLML UI dialogs - validates XML loading, placeholder resolution, and layout calculation
 */
public class VillagerInteractionDialogUITest {

    @BeforeClass
    public static void setUp() {
        TestBootstrap.initialize();
    }

    /**
     * TEST: Dialog XML loads successfully
     */
    @Test
    public void testDialogXMLLoads() throws Exception {
        XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
        ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
        
        Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
        
        assertNotNull("Dialog XML should load successfully", layoutElement);
        assertEquals("Root element should be 'part'", "part", layoutElement.getTagName());
        assertEquals("Root element ID should be 'villager_interaction_dialog'", "villager_interaction_dialog", 
            layoutElement.getAttribute("id"));
    }

    /**
     * TEST: Dialog layout dimensions are calculated correctly
     */
    @Test
    public void testDialogLayoutCalculation() throws Exception {
        XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
        
        // Set up placeholders
        Map<String, Object> placeholders = new HashMap<>();
        placeholders.put("villager_name", "Test Villager");
        placeholders.put("profession", "Farmer");
        placeholders.put("profession_level", "Journeyman");
        xmlLoader.setPlaceholders(placeholders);
        
        // Load XML
        ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
        Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
        
        // Build UI
        UIBuilder uiBuilder = new UIBuilder(null, xmlLoader.getXmlParser());
        boolean loaded = uiBuilder.loadFromXml(layoutElement, 1920, 1080, 1.0);
        
        assertTrue("UI should load successfully", loaded);
        
        // Verify root element exists and has dimensions
        BaseUIElement root = uiBuilder.getRootContainer();
        assertNotNull("Root element should exist", root);
        assertEquals("Root width should be 100% of viewport (1920)", 1920, root.getWidth());
        assertEquals("Root height should be 100% of viewport (1080)", 1080, root.getHeight());
        
        // Verify dialog_container has correct dimensions
        UIElement dialogContainer = uiBuilder.getElementById("dialog_container");
        assertNotNull("dialog_container should exist (available IDs: " + debugAvailableIds(uiBuilder) + ")", dialogContainer);
        assertEquals("dialog_container width should be 40% of screen (768)", 768, dialogContainer.getWidth());
        assertTrue("dialog_container height should be > 0", dialogContainer.getHeight() > 0);
    }
    
    private String debugAvailableIds(UIBuilder uiBuilder) {
        try {
            java.util.List<BaseUIElement> allElements = 
                uiBuilder.getElementsByType(BaseUIElement.class);
            StringBuilder ids = new StringBuilder();
            System.out.println("Total elements found: " + allElements.size());
            for (BaseUIElement elem : allElements) {
                if (elem.getId() != null) {
                    ids.append(elem.getId()).append(", ");
                    System.out.println("  Element: " + elem.getId() + " (" + elem.getClass().getSimpleName() + ")");
                }
            }
            String result = ids.length() > 0 ? ids.substring(0, ids.length() - 2) : "(none)";
            System.out.println("Available IDs: " + result);
            return result;
        } catch (Exception e) {
            System.out.println("Error getting IDs: " + e.getMessage());
            e.printStackTrace();
            return "(unable to debug)";
        }
    }

    /**
     * TEST: Button elements are created from XML
     */
    @Test
    public void testButtonElementsCreated() throws Exception {
        XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
        Map<String, Object> placeholders = new HashMap<>();
        placeholders.put("villager_name", "Test Villager");
        placeholders.put("profession", "Farmer");
        placeholders.put("profession_level", "Journeyman");
        xmlLoader.setPlaceholders(placeholders);
        
        ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
        Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
        
        UIBuilder uiBuilder = new UIBuilder(null, xmlLoader.getXmlParser());
        uiBuilder.loadFromXml(layoutElement, 1920, 1080, 1.0);
        
        // Verify buttons exist
        UIElement tradeButton = uiBuilder.getElementById("trade_button");
        assertNotNull("trade_button should exist", tradeButton);
        
        UIElement servicesButton = uiBuilder.getElementById("services_button");
        assertNotNull("services_button should exist", servicesButton);
        
        UIElement nevermindButton = uiBuilder.getElementById("nevermind_button");
        assertNotNull("nevermind_button should exist", nevermindButton);
        
        // Verify button dimensions
        assertTrue("trade_button width should be > 0", tradeButton.getWidth() > 0);
        assertTrue("trade_button height should be > 0", tradeButton.getHeight() > 0);
    }

    /**
     * TEST: Text elements with placeholders are created
     */
    @Test
    public void testTextElementsCreated() throws Exception {
        XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
        Map<String, Object> placeholders = new HashMap<>();
        placeholders.put("villager_name", "Test Villager");
        placeholders.put("profession", "Farmer");
        placeholders.put("profession_level", "Journeyman");
        xmlLoader.setPlaceholders(placeholders);
        
        ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
        Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
        
        UIBuilder uiBuilder = new UIBuilder(null, xmlLoader.getXmlParser());
        uiBuilder.loadFromXml(layoutElement, 1920, 1080, 1.0);
        
        // Verify text elements exist
        UIElement villagerNameText = uiBuilder.getElementById("villager_name_text");
        assertNotNull("villager_name_text should exist", villagerNameText);
        
        UIElement professionText = uiBuilder.getElementById("profession_text");
        assertNotNull("profession_text should exist", professionText);
        
        UIElement greetingText = uiBuilder.getElementById("greeting_text");
        assertNotNull("greeting_text should exist", greetingText);
        
        // Verify text elements have dimensions
        assertTrue("villager_name_text width should be > 0", villagerNameText.getWidth() > 0);
        assertTrue("villager_name_text height should be > 0", villagerNameText.getHeight() > 0);
    }

    /**
     * TEST: Child elements scale with parent when using percentage widths
     */
    @Test
    public void testPercentageWidthScaling() throws Exception {
        XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
        Map<String, Object> placeholders = new HashMap<>();
        placeholders.put("villager_name", "Test Villager");
        placeholders.put("profession", "Farmer");
        placeholders.put("profession_level", "Journeyman");
        xmlLoader.setPlaceholders(placeholders);
        
        ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
        Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
        
        UIBuilder uiBuilder = new UIBuilder(null, xmlLoader.getXmlParser());
        uiBuilder.loadFromXml(layoutElement, 1920, 1080, 1.0);
        
        UIElement dialogContainer = uiBuilder.getElementById("dialog_container");
        UIElement tradeButton = uiBuilder.getElementById("trade_button");
        
        assertNotNull("dialog_container should exist", dialogContainer);
        assertNotNull("trade_button should exist", tradeButton);
        
        // 100% resolves against the immediate parent's content width, excluding dialog padding.
        UIElement buttonContainer = uiBuilder.getElementById("button_container");
        assertNotNull(buttonContainer);
        assertEquals("Button width should equal button_container width", buttonContainer.getWidth(), tradeButton.getWidth());
        assertEquals("Dialog has 8px padding on each side", dialogContainer.getWidth() - 16, buttonContainer.getWidth());
    }

    /**
     * TEST: Dialog scales with different screen sizes
     */
    @Test
    public void testDialogResponsiveness() throws Exception {
        // Test with different viewport sizes
        int[][] viewports = {
            {800, 600},      // Small screen
            {1920, 1080},    // Full HD
            {3840, 2160}     // 4K
        };
        
        for (int[] viewport : viewports) {
            XMLAwareLayoutLoader xmlLoader = new XMLAwareLayoutLoader();
            Map<String, Object> placeholders = new HashMap<>();
            placeholders.put("villager_name", "Test Villager");
            placeholders.put("profession", "Farmer");
            placeholders.put("profession_level", "Journeyman");
            xmlLoader.setPlaceholders(placeholders);
            
            ResourceLocation layoutLocation = ResourceLocation.fromNamespaceAndPath("vwam", "ui/villager_interaction_dialog");
            Element layoutElement = xmlLoader.loadLayoutAsElement(layoutLocation);
            
            UIBuilder uiBuilder = new UIBuilder(null, xmlLoader.getXmlParser());
            uiBuilder.loadFromXml(layoutElement, viewport[0], viewport[1], 1.0);
            
            UIElement dialogContainer = uiBuilder.getElementById("dialog_container");
            assertNotNull("dialog_container should exist for viewport " + viewport[0] + "x" + viewport[1], dialogContainer);
            
            // Dialog should be 40% of viewport width
            int expectedWidth = (int) (viewport[0] * 0.4);
            assertEquals("Dialog width should be 40% of viewport width for " + viewport[0] + "x" + viewport[1],
                expectedWidth, dialogContainer.getWidth());
        }
    }
}
