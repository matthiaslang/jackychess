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
        TestConfigurableClass.resetToDefaults();
    }

    @Test
    public void testRegisterConfigurableListening_staticIntField() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(100);

        DebugOptions.addRawOptionVal("staticIntField", "42");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(42);
    }

    @Test
    public void testRegisterConfigurableListening_staticStringField() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        assertThat(TestConfigurableClass.staticStringField).isEqualTo("default");

        DebugOptions.addRawOptionVal("staticStringField", "updatedValue");

        assertThat(TestConfigurableClass.staticStringField).isEqualTo("updatedValue");
    }

    @Test
    public void testRegisterConfigurableListening_nonStaticFieldsIgnored() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        TestConfigurableClass instance = new TestConfigurableClass();
        assertThat(instance.instanceIntField).isEqualTo(200);
        assertThat(instance.instanceStringField).isEqualTo("instanceDefault");

        DebugOptions.addRawOptionVal("instanceIntField", "999");
        DebugOptions.addRawOptionVal("instanceStringField", "shouldNotChange");

        // Instance fields should NOT be changed by static configuration
        assertThat(instance.instanceIntField).isEqualTo(200);
        assertThat(instance.instanceStringField).isEqualTo("instanceDefault");
    }

    @Test
    public void testRegisterConfigurableListening_multipleFields() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        DebugOptions.addRawOptionVal("staticIntField", "55");
        DebugOptions.addRawOptionVal("staticStringField", "multi");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(55);
        assertThat(TestConfigurableClass.staticStringField).isEqualTo("multi");
    }

    @Test
    public void testRegisterConfigurableListening_unknownOptionIgnored() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        DebugOptions.addRawOptionVal("nonExistentField", "someValue");

        // Fields should remain at defaults since no matching field exists
        assertThat(TestConfigurableClass.staticIntField).isEqualTo(100);
        assertThat(TestConfigurableClass.staticStringField).isEqualTo("default");
    }

    @Test
    public void testResetConfigValues_preservesRegisteredClasses() {
        DebugOptions.registerConfigurableClass(TestConfigurableClass.class);

        DebugOptions.addRawOptionVal("staticIntField", "77");
        assertThat(TestConfigurableClass.staticIntField).isEqualTo(77);

        // Reset config values and reset static field to default
        TestConfigurableClass.resetToDefaults();

        // After reset, the registered class should still be configured
        DebugOptions.addRawOptionVal("staticIntField", "88");

        assertThat(TestConfigurableClass.staticIntField).isEqualTo(88);
    }

}
