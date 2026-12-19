package org.mattlang.jc;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;

public class DebugOptions {

    /**
     * contains input of all uci options as raw string values. useful for internally used
     * options used during development or for tuning.
     */
    private static HashMap<String, String> rawOptions = new HashMap<>();

    private static HashSet<ConfigurationListener> configurableListeningObjects = new HashSet<>();
    private static HashSet<Class<?>> staticConfigurableClasses = new HashSet<>();

    public static void registerConfigurableListeningObject(ConfigurationListener o) {
        configurableListeningObjects.add(o);
    }

    public static void registerConfigurableClass(Class<?> clazz) {
        staticConfigurableClasses.add(clazz);
    }


    public static void addRawOptionVal(String option, String value) {
        rawOptions.put(option, value);

        for (ConfigurationListener configurableListeningObject : configurableListeningObjects) {
            configureOptions(configurableListeningObject);
            configurableListeningObject.configChanged();
        }

        for (Class<?> clazz : staticConfigurableClasses) {
            configureStaticOptions(clazz);
        }
    }


    private static void configureStaticOptions(Class<?> clazz) {
        for (Field declaredField : clazz.getDeclaredFields()) {
            if (!Modifier.isStatic(declaredField.getModifiers())) {
                continue;
            }
            UciConfigParam uciConfigParam = declaredField.getAnnotation(UciConfigParam.class);
            if (uciConfigParam != null) {
                setConfiguredValue(null, declaredField);
            }
        }
    }


    private static void configureOptions(Object object) {
        for (Field declaredField : object.getClass().getDeclaredFields()) {
            UciConfigParam uciConfigParam = declaredField.getAnnotation(UciConfigParam.class);
            if (uciConfigParam != null) {
                setConfiguredValue(object, declaredField);
            }
        }
    }

    private static void setConfiguredValue(Object object, Field declaredField) {
        String optionsVal = rawOptions.get(declaredField.getName());
        if (optionsVal != null) {
            boolean isStatic = Modifier.isStatic(declaredField.getModifiers());
            Object target = isStatic ? null : object;
            if (declaredField.getType() == String.class) {
                setFieldValue(target, declaredField, optionsVal);
            } else if (declaredField.getType() == Integer.class || declaredField.getType() == int.class) {
                int converted = Integer.parseInt(optionsVal);
                setFieldValue(target, declaredField, converted);
            } else {
                throw new IllegalStateException("not supported type for conf params!" + declaredField.getType().getSimpleName());
            }
        }
    }

    private static void setFieldValue(Object eval, Field declaredField, Object intVal) {
        try {
            declaredField.setAccessible(true);
            declaredField.set(eval, intVal);
        } catch (IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }
}
