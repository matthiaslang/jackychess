package org.mattlang.jc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

public class ConfigValuesTest {

    /**
     * A test class with static and instance fields annotated with @UciConfigParam.
     */
    public static class TestConfigurableClass {
        @UciConfigParam
        public static int staticIntField = 100;

        @UciConfigParam
        public static String staticStringField = "default";

        @UciConfigParam
        public int instanceIntField = 200;

        @UciConfigParam
        public String instanceStringField = "instanceDefault";

        public static void resetToDefaults() {
            staticIntField = 100;
            staticStringField = "default";
        }
    }

    @BeforeEach
    public void setUp() {
        ConfigValues.resetConfigValues();
        TestConfigurableClass.resetToDefaults();
    }

    @Test
    public void testRegisterConfigurableListening_staticIntField() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(100);

        configValues.addRawOptionVal("staticIntField", "42");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(42);
    }

    @Test
    public void testRegisterConfigurableListening_staticStringField() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        assertThat(TestConfigurableClass.staticStringField).isEqualTo("default");

        configValues.addRawOptionVal("staticStringField", "updatedValue");

        assertThat(TestConfigurableClass.staticStringField).isEqualTo("updatedValue");
    }

    @Test
    public void testRegisterConfigurableListening_nonStaticFieldsIgnored() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        TestConfigurableClass instance = new TestConfigurableClass();
        assertThat(instance.instanceIntField).isEqualTo(200);
        assertThat(instance.instanceStringField).isEqualTo("instanceDefault");

        configValues.addRawOptionVal("instanceIntField", "999");
        configValues.addRawOptionVal("instanceStringField", "shouldNotChange");

        // Instance fields should NOT be changed by static configuration
        assertThat(instance.instanceIntField).isEqualTo(200);
        assertThat(instance.instanceStringField).isEqualTo("instanceDefault");
    }

    @Test
    public void testRegisterConfigurableListening_multipleFields() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        configValues.addRawOptionVal("staticIntField", "55");
        configValues.addRawOptionVal("staticStringField", "multi");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(55);
        assertThat(TestConfigurableClass.staticStringField).isEqualTo("multi");
    }

    @Test
    public void testRegisterConfigurableListening_unknownOptionIgnored() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        configValues.addRawOptionVal("nonExistentField", "someValue");

        // Fields should remain at defaults since no matching field exists
        assertThat(TestConfigurableClass.staticIntField).isEqualTo(100);
        assertThat(TestConfigurableClass.staticStringField).isEqualTo("default");
    }

    @Test
    public void testResetConfigValues_preservesRegisteredClasses() {
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(TestConfigurableClass.class);

        configValues.addRawOptionVal("staticIntField", "77");
        assertThat(TestConfigurableClass.staticIntField).isEqualTo(77);

        // Reset config values and reset static field to default
        TestConfigurableClass.resetToDefaults();
        ConfigValues.resetConfigValues();

        // After reset, the registered class should still be configured
        ConfigValues.getConfigValues().addRawOptionVal("staticIntField", "88");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(88);
    }

    @Test
    public void testRegisterConfigurableListening_withNegaMaxAlphaBetaPVS() throws Exception {
        // NegaMaxAlphaBetaPVS registers itself in a static block on the original singleton.
        // After resetConfigValues in setUp, we need to re-register it on the new instance.
        ConfigValues configValues = ConfigValues.getConfigValues();
        configValues.registerConfigurableClass(org.mattlang.jc.engine.search.NegaMaxAlphaBetaPVS.class);

        // Set a static int field from NegaMaxAlphaBetaPVS
        configValues.addRawOptionVal("lmrFactor", "5");

        // Verify via reflection since the field is private
        java.lang.reflect.Field field = org.mattlang.jc.engine.search.NegaMaxAlphaBetaPVS.class.getDeclaredField("lmrFactor");
        field.setAccessible(true);
        assertThat(field.getInt(null)).isEqualTo(5);
    }
}
