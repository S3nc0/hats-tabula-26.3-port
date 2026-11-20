/*
 * iChunUtil
 * Copyright (C) iChun
 * Licensed under the GNU Lesser General Public License v3.0 (LGPL-3.0)
 * Modified 2026 for the 26.3 Fabric port
 */
package ichunport.ichunutil.common.config;

import com.google.common.base.Splitter;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSyntaxException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.StringWriter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ConfigToToml
{
    private static final Logger LOGGER = LoggerFactory.getLogger("ichunutil_port");
    private static final Splitter ON_LINE_BREAK = Splitter.on("\n");
    private static final Gson GSON = new Gson();

    private ConfigToToml() {}

    //The TomlWriter sucks
    public static String convertToToml(ConfigBase config, boolean minify)
    {
        StringWriter writer = new StringWriter();

        for(ConfigBase.Category category : config.categories)
        {
            //Write the category's comment
            if(category.comment != null && !minify) writeComment(writer, category.comment, false);
            writeKey(writer, category.name);
            if(!minify) writer.write("\n");

            for(ConfigBase.Category.Entry entry : category.getEntries())
            {
                if(entry.prop.skip()) continue;
                if(entry.comment != null && !minify) writeComment(writer, entry.comment, true);
                if(!minify) writeOptions(writer, entry);
                writeField(writer, entry, config);
                if(!minify) writer.write("\n");
            }
        }

        return writer.toString();
    }

    private static void writeField(StringWriter writer, ConfigBase.Category.Entry entry, ConfigBase config)
    {
        writer.write("\t");
        try
        {
            String value = GSON.toJson(entry.field.get(config));
            writer.write(entry.field.getName());
            writer.write(" = ");
            writer.write(value);
        }
        catch(IllegalAccessException e)
        {
            LOGGER.error("Error getting field value {} for config {}", entry.field.getName(), config.getClass().getName(), e);

            writer.write("# UMMM Something went wrong, you might wanna check your console and report this to the dev.");
        }
        writer.write("\n");
    }

    private static void writeOptions(StringWriter writer, ConfigBase.Category.Entry entry)
    {
        if(entry.prop.values().length > 0 && !entry.prop.values()[0].isEmpty())
        {
            //Allowed values
            writer.write("\t# Allowed Values: ");

            for(int i = 0; i < entry.prop.values().length; i++)
            {
                writer.write(entry.prop.values()[i]);

                if(i < entry.prop.values().length - 1)
                {
                    writer.write(", ");
                }
            }
            writer.write("\n");
        }
        else if(entry.field.getType().isEnum())
        {
            //Allowed values
            writer.write("\t# Allowed Values: ");
            Object[] enums = entry.field.getType().getEnumConstants();
            for(int i = 0; i < enums.length; i++)
            {
                writer.write(enums[i].toString());

                if(i < enums.length - 1)
                {
                    writer.write(", ");
                }
            }
            writer.write("\n");
        }
        else if(entry.field.getType() == int.class || entry.field.getType() == double.class)
        {
            //Range
            writer.write("\t# Range: ");

            boolean isInt = entry.field.getType() == int.class;
            if(entry.prop.intBool())
            {
                writer.write("0 ~ 1");
            }
            else if(entry.prop.min() != -Double.MAX_VALUE) //has a minimum
            {
                if(entry.prop.max() != Double.MAX_VALUE) //has a maximum
                {
                    writer.write(isInt ? Integer.toString((int)Math.floor(entry.prop.min())) : Double.toString(entry.prop.min()));
                    writer.write(" ~ ");
                    writer.write(isInt ? Integer.toString((int)Math.floor(entry.prop.max())) : Double.toString(entry.prop.max()));
                }
                else //has a minimum, no maximum
                {
                    writer.write("> ");
                    writer.write(isInt ? Integer.toString((int)Math.floor(entry.prop.min())) : Double.toString(entry.prop.min()));
                }
            }
            else if(entry.prop.max() != Double.MAX_VALUE) //has a max, no min
            {
                writer.write("< ");
                writer.write(isInt ? Integer.toString((int)Math.floor(entry.prop.max())) : Double.toString(entry.prop.max()));
            }
            else
            {
                writer.write("Go wild, but not too wild");
            }
            writer.write("\n");
        }
    }

    private static void writeKey(StringWriter writer, String name)
    {
        writer.write("[");
        writer.write(name);
        writer.write("]");
        writer.write("\n");
    }

    private static void writeComment(StringWriter writer, String comment, boolean indent)
    {
        String prefix = indent ? "\t" : "";
        List<String> lines = ON_LINE_BREAK.splitToList(comment);
        for(String line : lines)
        {
            writer.write(prefix);
            writer.write("# ");
            writer.write(line);
            writer.write("\n"); //new line
        }
    }

    public static boolean readTomlFromString(ConfigBase config, String s, boolean isReload) throws IllegalStateException, IllegalAccessException
    {
        if(s == null)
        {
            LOGGER.warn("Config content for {} is null; restoring defaults.", config.getFileName());
            config.resetToDefaults();
            return false;
        }

        Map<String, Object> parsedToml;
        try
        {
            parsedToml = parseTomlToSectionMap(s);
        }
        catch(IllegalArgumentException e)
        {
            LOGGER.warn("Corrupt TOML syntax in config {}: {}. Restoring default values.", config.getFileName(), e.getMessage());
            config.resetToDefaults();
            return false;
        }

        return assignValuesFromToml(config, parsedToml, isReload);
    }

    public static boolean assignValuesFromToml(ConfigBase config, Map<String, Object> tomlMap, boolean isReload) throws IllegalAccessException, IllegalStateException
    {
        HashMap<ConfigBase.Category.Entry, Object> entryToValue = new HashMap<>();
        HashMap<String, Object> tomlToValue = new HashMap<>();

        for(ConfigBase.Category category : config.categories)
        {
            for(ConfigBase.Category.Entry entry : category.getEntries())
            {
                if(entry.prop.skip()) continue;
                entryToValue.put(entry, entry.field.get(config));
            }
        }

        // Reset all fields to defaults first so missing or invalid entries always fall back to defaults
        config.resetToDefaults();

        // First layer is the name of each category (or flat key-value if top-level)
        tomlMap.forEach((k, v) -> {
            if(v instanceof Map<?, ?> sectionMap)
            {
                sectionMap.forEach((sk, sv) -> {
                    if(sk instanceof String strKey)
                    {
                        tomlToValue.put(strKey, sv);
                    }
                });
            }
            else
            {
                tomlToValue.put(k, v);
            }
        });

        boolean[] hadValueWarning = new boolean[] { false };

        // We have all the entries and all the toml values, compare them to see if they are valid
        entryToValue.entrySet().removeIf(e -> {
            ConfigBase.Category.Entry entry = e.getKey();
            String fieldName = entry.field.getName();
            Object oriValue = e.getValue();
            if(tomlToValue.containsKey(fieldName))
            {
                try
                {
                    Object tomlValue = tomlToValue.get(fieldName);

                    //Check if the value is compatible with the field, if it is, assign the new value, mark for change if isReload
                    if(entry.field.getType() == int.class) //doubles are handled separately cause Number is weird
                    {
                        if(tomlValue instanceof Number number)
                        {
                            double rawDouble = number.doubleValue();
                            if(Double.isNaN(rawDouble) || Double.isInfinite(rawDouble))
                            {
                                LOGGER.warn("Invalid numeric value {} for {} in config {}; using default.", tomlValue, fieldName, config.getFileName());
                                hadValueWarning[0] = true;
                                return false;
                            }

                            int minBound = entry.prop.intBool()
                                ? 0
                                : (entry.prop.min() == -Double.MAX_VALUE ? Integer.MIN_VALUE : (int)Math.ceil(entry.prop.min()));
                            int maxBound = entry.prop.intBool()
                                ? 1
                                : (entry.prop.max() == Double.MAX_VALUE ? Integer.MAX_VALUE : (int)Math.floor(entry.prop.max()));

                            long rawLong = number.longValue();
                            int newValue;
                            if(rawLong < minBound || rawDouble < minBound)
                            {
                                newValue = minBound;
                                LOGGER.warn("Value {} for {} in config {} is below minimum {}; clamping to {}.", tomlValue, fieldName, config.getFileName(), minBound, newValue);
                                hadValueWarning[0] = true;
                            }
                            else if(rawLong > maxBound || rawDouble > maxBound)
                            {
                                newValue = maxBound;
                                LOGGER.warn("Value {} for {} in config {} is above maximum {}; clamping to {}.", tomlValue, fieldName, config.getFileName(), maxBound, newValue);
                                hadValueWarning[0] = true;
                            }
                            else
                            {
                                newValue = number.intValue();
                            }

                            entry.field.set(config, newValue);

                            if(isReload && !Objects.equals(oriValue, newValue))
                            {
                                config.onPropertyChanged(true, fieldName, entry.field, oriValue, newValue);
                            }
                            tomlToValue.remove(fieldName);
                            return true;
                        }
                    }
                    else if(entry.field.getType() == double.class) //doubles are handled separately cause Number is weird
                    {
                        if(tomlValue instanceof Number number)
                        {
                            double rawDouble = number.doubleValue();
                            if(Double.isNaN(rawDouble) || Double.isInfinite(rawDouble))
                            {
                                LOGGER.warn("Invalid double value {} for {} in config {}; using default.", tomlValue, fieldName, config.getFileName());
                                hadValueWarning[0] = true;
                                return false;
                            }

                            double minBound = entry.prop.min();
                            double maxBound = entry.prop.max();
                            double newValue = rawDouble;
                            if(newValue < minBound)
                            {
                                newValue = minBound;
                                LOGGER.warn("Value {} for {} in config {} is below minimum {}; clamping to {}.", tomlValue, fieldName, config.getFileName(), minBound, newValue);
                                hadValueWarning[0] = true;
                            }
                            else if(newValue > maxBound)
                            {
                                newValue = maxBound;
                                LOGGER.warn("Value {} for {} in config {} is above maximum {}; clamping to {}.", tomlValue, fieldName, config.getFileName(), maxBound, newValue);
                                hadValueWarning[0] = true;
                            }

                            entry.field.set(config, newValue);

                            if(isReload && !Objects.equals(oriValue, newValue))
                            {
                                config.onPropertyChanged(true, fieldName, entry.field, oriValue, newValue);
                            }
                            tomlToValue.remove(fieldName);
                            return true;
                        }
                    }
                    else if(entry.field.getType() == boolean.class)
                    {
                        if(tomlValue instanceof Boolean)
                        {
                            entry.field.set(config, tomlValue);

                            if(isReload && !Objects.equals(oriValue, tomlValue))
                            {
                                config.onPropertyChanged(true, fieldName, entry.field, oriValue, tomlValue);
                            }
                            tomlToValue.remove(fieldName);
                            return true;
                        }
                    }
                    else if(entry.field.getType() == String.class)
                    {
                        if(tomlValue instanceof String newValue)
                        {
                            boolean invalid = config.isStringValid(entry, newValue);

                            if(!invalid)
                            {
                                entry.field.set(config, newValue);

                                if(isReload && !Objects.equals(oriValue, newValue))
                                {
                                    config.onPropertyChanged(true, fieldName, entry.field, oriValue, newValue);
                                }
                                tomlToValue.remove(fieldName);
                                return true;
                            }
                        }
                    }
                    else if(entry.field.getType().isEnum())
                    {
                        if(tomlValue instanceof String newValue)
                        {
                            Object[] enumConstants = entry.field.getType().getEnumConstants();
                            for(Object enumConstant : enumConstants)
                            {
                                if(enumConstant.toString().equals(newValue))
                                {
                                    entry.field.set(config, enumConstant);

                                    if(isReload && !Objects.equals(oriValue, enumConstant))
                                    {
                                        config.onPropertyChanged(true, fieldName, entry.field, oriValue, enumConstant);
                                    }
                                    tomlToValue.remove(fieldName);
                                    return true;
                                }
                            }
                        }
                    }
                    else if(List.class.isAssignableFrom(entry.field.getType()))
                    {
                        if(tomlValue instanceof List<?>)
                        {
                            List<?> rawList = GSON.fromJson(GSON.toJson(tomlValue), List.class);
                            ArrayList<Object> newList = new ArrayList<>();
                            if(rawList != null)
                            {
                                newList.addAll(rawList);
                            }

                            if(!newList.isEmpty())
                            {
                                ArrayList<Object> newListInts = new ArrayList<>();
                                boolean isAllInts = true;
                                for(Object o : newList)
                                {
                                    if(o instanceof Double d)
                                    {
                                        if(d.intValue() == d)
                                        {
                                            newListInts.add(d.intValue());
                                            continue;
                                        }
                                    }
                                    isAllInts = false;
                                    break;
                                }
                                if(isAllInts)
                                {
                                    newList = newListInts;
                                }
                            }

                            if(!(entry.prop.validator().equals("undefined") || entry.prop.validator().isEmpty()))
                            {
                                newList.removeIf(o -> !config.validate(config.getValidatorMethod(entry.prop.validator()), o));
                            }

                            entry.field.set(config, newList);

                            if(isReload && !Objects.equals(oriValue, newList))
                            {
                                config.onPropertyChanged(true, fieldName, entry.field, oriValue, newList);
                            }
                            tomlToValue.remove(fieldName);
                            return true;
                        }
                    }
                }
                catch(IllegalAccessException ex)
                {
                    LOGGER.error("Error with setting field {} with object {} from config {}", fieldName, tomlToValue.get(fieldName), config.getFileName(), ex);
                }
            }
            return false;
        });

        boolean errorFree = !hadValueWarning[0] && entryToValue.isEmpty() && tomlToValue.isEmpty();

        for(ConfigBase.Category.Entry entry : entryToValue.keySet())
        {
            if(tomlToValue.containsKey(entry.field.getName()))
            {
                LOGGER.warn("Error getting value for {} from config {}. Config value invalid: {}.", entry.field.getName(), config.getFileName(), tomlToValue.get(entry.field.getName()));
                tomlToValue.remove(entry.field.getName());
            }
            else
            {
                LOGGER.warn("Error getting value for {} from config {}. Does not exist in config.", entry.field.getName(), config.getFileName());
            }
        }

        for(String s : tomlToValue.keySet())
        {
            LOGGER.warn("Discarding key {} in config {}. No such field exists in config.", s, config.getFileName());
        }

        return errorFree;
    }

    /**
     * Parses a TOML string into a map of category -> (key -> value).
     * Throws IllegalArgumentException if any malformed TOML syntax is encountered.
     */
    static Map<String, Object> parseTomlToSectionMap(String content)
    {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> currentSection = new LinkedHashMap<>();
        root.put("", currentSection);

        String[] lines = content.split("\r?\n", -1);
        int i = 0;
        while(i < lines.length)
        {
            String rawLine = lines[i];
            String stripped = stripCommentOutsideQuotes(rawLine).trim();
            i++;

            if(stripped.isEmpty())
            {
                continue;
            }

            if(stripped.startsWith("["))
            {
                if(!stripped.endsWith("]") || stripped.length() < 3)
                {
                    throw new IllegalArgumentException("Malformed section header: " + stripped);
                }
                String sectionName = stripped.substring(1, stripped.length() - 1).trim();
                if(sectionName.isEmpty() || sectionName.contains("[") || sectionName.contains("]") || sectionName.contains("="))
                {
                    throw new IllegalArgumentException("Invalid section name: " + sectionName);
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> section = (Map<String, Object>)root.computeIfAbsent(sectionName, k -> new LinkedHashMap<String, Object>());
                currentSection = section;
                continue;
            }

            int eqIdx = findEqualsOutsideQuotes(stripped);
            if(eqIdx <= 0)
            {
                throw new IllegalArgumentException("Expected key = value on line: " + stripped);
            }

            String key = stripped.substring(0, eqIdx).trim();
            if(key.isEmpty() || !isValidKey(key))
            {
                throw new IllegalArgumentException("Invalid TOML key: " + key);
            }

            StringBuilder valueBuilder = new StringBuilder(stripped.substring(eqIdx + 1).trim());
            if(valueBuilder.isEmpty())
            {
                throw new IllegalArgumentException("Missing value for key: " + key);
            }

            // Support multi-line arrays: accumulate lines while square brackets are unbalanced
            int bracketDepth = countBracketBalance(valueBuilder.toString());
            while(bracketDepth > 0 && i < lines.length)
            {
                String nextLine = stripCommentOutsideQuotes(lines[i]).trim();
                i++;
                if(!nextLine.isEmpty())
                {
                    valueBuilder.append(' ').append(nextLine);
                    bracketDepth = countBracketBalance(valueBuilder.toString());
                }
            }

            if(bracketDepth != 0)
            {
                throw new IllegalArgumentException("Unbalanced brackets in value for key: " + key);
            }

            Object parsedValue = parseTomlValue(valueBuilder.toString().trim());
            currentSection.put(key, parsedValue);
        }

        if(currentSection == root.get("") && currentSection.isEmpty())
        {
            root.remove("");
        }

        return root;
    }

    private static boolean isValidKey(String key)
    {
        for(int i = 0; i < key.length(); i++)
        {
            char c = key.charAt(i);
            if(!(Character.isLetterOrDigit(c) || c == '_' || c == '-'))
            {
                return false;
            }
        }
        return true;
    }

    private static String stripCommentOutsideQuotes(String line)
    {
        boolean inDouble = false;
        boolean inSingle = false;
        boolean escaped = false;

        for(int i = 0; i < line.length(); i++)
        {
            char c = line.charAt(i);
            if(escaped)
            {
                escaped = false;
                continue;
            }
            if(inDouble)
            {
                if(c == '\\')
                {
                    escaped = true;
                }
                else if(c == '"')
                {
                    inDouble = false;
                }
            }
            else if(inSingle)
            {
                if(c == '\'')
                {
                    inSingle = false;
                }
            }
            else
            {
                if(c == '"')
                {
                    inDouble = true;
                }
                else if(c == '\'')
                {
                    inSingle = true;
                }
                else if(c == '#')
                {
                    return line.substring(0, i);
                }
            }
        }

        if(inDouble || inSingle || escaped)
        {
            throw new IllegalArgumentException("Unclosed string literal on line: " + line);
        }
        return line;
    }

    private static int findEqualsOutsideQuotes(String line)
    {
        boolean inDouble = false;
        boolean inSingle = false;
        boolean escaped = false;

        for(int i = 0; i < line.length(); i++)
        {
            char c = line.charAt(i);
            if(escaped)
            {
                escaped = false;
                continue;
            }
            if(inDouble)
            {
                if(c == '\\') escaped = true;
                else if(c == '"') inDouble = false;
            }
            else if(inSingle)
            {
                if(c == '\'') inSingle = false;
            }
            else
            {
                if(c == '"') inDouble = true;
                else if(c == '\'') inSingle = true;
                else if(c == '=') return i;
            }
        }
        return -1;
    }

    private static int countBracketBalance(String s)
    {
        boolean inDouble = false;
        boolean inSingle = false;
        boolean escaped = false;
        int depth = 0;

        for(int i = 0; i < s.length(); i++)
        {
            char c = s.charAt(i);
            if(escaped)
            {
                escaped = false;
                continue;
            }
            if(inDouble)
            {
                if(c == '\\') escaped = true;
                else if(c == '"') inDouble = false;
            }
            else if(inSingle)
            {
                if(c == '\'') inSingle = false;
            }
            else
            {
                if(c == '"') inDouble = true;
                else if(c == '\'') inSingle = true;
                else if(c == '[') depth++;
                else if(c == ']')
                {
                    depth--;
                    if(depth < 0)
                    {
                        return -1;
                    }
                }
            }
        }
        return depth;
    }

    private static Object parseTomlValue(String rawValue)
    {
        if(rawValue.isEmpty())
        {
            throw new IllegalArgumentException("Empty value");
        }

        // Literal single-quoted string
        if(rawValue.startsWith("'"))
        {
            if(rawValue.length() < 2 || !rawValue.endsWith("'") || rawValue.indexOf('\'', 1) != rawValue.length() - 1)
            {
                throw new IllegalArgumentException("Invalid single-quoted string: " + rawValue);
            }
            return rawValue.substring(1, rawValue.length() - 1);
        }

        // Double-quoted string
        if(rawValue.startsWith("\""))
        {
            try
            {
                JsonElement element = JsonParser.parseString(rawValue);
                if(element.isJsonPrimitive() && element.getAsJsonPrimitive().isString())
                {
                    return element.getAsString();
                }
            }
            catch(JsonSyntaxException e)
            {
                throw new IllegalArgumentException("Malformed string literal: " + rawValue, e);
            }
            throw new IllegalArgumentException("Invalid string literal: " + rawValue);
        }

        // Array
        if(rawValue.startsWith("["))
        {
            if(!rawValue.endsWith("]"))
            {
                throw new IllegalArgumentException("Unclosed array: " + rawValue);
            }
            // Allow trailing comma before closing bracket in TOML arrays
            String normalizedArray = rawValue.replaceAll(",\\s*]", "]");
            try
            {
                JsonElement element = JsonParser.parseString(normalizedArray);
                if(element.isJsonArray())
                {
                    return convertJsonArray(element.getAsJsonArray());
                }
            }
            catch(JsonSyntaxException e)
            {
                throw new IllegalArgumentException("Malformed array value: " + rawValue, e);
            }
            throw new IllegalArgumentException("Invalid array value: " + rawValue);
        }

        // Boolean
        if("true".equals(rawValue))
        {
            return Boolean.TRUE;
        }
        if("false".equals(rawValue))
        {
            return Boolean.FALSE;
        }

        // Numeric (TOML allows underscores between digits)
        String cleanNumber = rawValue.replace("_", "");
        try
        {
            if(cleanNumber.contains(".") || cleanNumber.contains("e") || cleanNumber.contains("E"))
            {
                double d = Double.parseDouble(cleanNumber);
                if(Double.isNaN(d) || Double.isInfinite(d))
                {
                    throw new IllegalArgumentException("Non-finite number in TOML: " + rawValue);
                }
                return d;
            }
            else
            {
                return Long.parseLong(cleanNumber);
            }
        }
        catch(NumberFormatException e)
        {
            throw new IllegalArgumentException("Unrecognized TOML value: " + rawValue, e);
        }
    }

    private static List<Object> convertJsonArray(JsonArray jsonArray)
    {
        List<Object> list = new ArrayList<>(jsonArray.size());
        for(JsonElement el : jsonArray)
        {
            if(el.isJsonPrimitive())
            {
                JsonPrimitive prim = el.getAsJsonPrimitive();
                if(prim.isBoolean())
                {
                    list.add(prim.getAsBoolean());
                }
                else if(prim.isNumber())
                {
                    double d = prim.getAsDouble();
                    if(Double.isNaN(d) || Double.isInfinite(d))
                    {
                        throw new IllegalArgumentException("Non-finite number in TOML array");
                    }
                    list.add(d);
                }
                else if(prim.isString())
                {
                    list.add(prim.getAsString());
                }
                else
                {
                    throw new IllegalArgumentException("Unsupported array element: " + el);
                }
            }
            else if(el.isJsonArray())
            {
                list.add(convertJsonArray(el.getAsJsonArray()));
            }
            else
            {
                throw new IllegalArgumentException("Unsupported array element: " + el);
            }
        }
        return list;
    }
}
