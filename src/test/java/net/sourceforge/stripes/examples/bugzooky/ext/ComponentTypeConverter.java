/* Copyright 2009 Ben Gunter
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package net.sourceforge.stripes.examples.bugzooky.ext;

import java.util.Collection;
import java.util.Locale;

import com.legacytonew.bugzooky.components.domain.Component;
import com.legacytonew.bugzooky.components.application.ComponentService;
import net.sourceforge.stripes.integration.spring.SpringBean;
import net.sourceforge.stripes.util.HtmlUtil;
import net.sourceforge.stripes.validation.SimpleError;
import net.sourceforge.stripes.validation.TypeConverter;
import net.sourceforge.stripes.validation.ValidationError;

/**
 * A {@link TypeConverter} that parses its input string to an integer and queries the
 * {@link ComponentService} for a {@link Component} object with that ID. If no {@link Component}
 * with the ID is found, then it simply returns null. If the input string cannot be parsed as an
 * integer, then this {@link TypeConverter} adds a validation error and returns null.
 * 
 * @author Ben Gunter
 */
public class ComponentTypeConverter implements TypeConverter<Component> {

    /** Injected by Stripes' Spring integration when Stripes creates the converter (W2.S5). */
    @SpringBean
    private ComponentService componentService;

    /**
     * Attempt to parse the input string to an integer and look up the {@link Component} with that
     * ID using a {@link ComponentService}.
     * 
     * @param input The input string to be parsed as the Component ID.
     * @param targetType The type of object we're supposed to be returning.
     * @param errors The validation errors for this request. If the input string cannot be parsed,
     *            then we will add a new {@link ValidationError} to this collection and return null.
     */
    public Component convert(String input, Class<? extends Component> targetType,
            Collection<ValidationError> errors) {
        Component component = null;

        try {
            int id = Integer.valueOf(input);
            component = componentService.find(id).orElse(null);
        }
        catch (NumberFormatException e) {
            // DEV-016 (W3.S5): name the value typed. {0} is the field's name, {1} the value Stripes picks
            // for the field (the wrong one when a field has several), {2} the first parameter here.
            // Stripes escapes {1}, not {2}, so the value is escaped here.
            errors.add(new SimpleError("The number {2} is not a valid Component ID", HtmlUtil.encode(input)));
        }

        return component;
    }

    /** This is specified in the {@link TypeConverter} interface, but it is not used here. */
    public void setLocale(Locale locale) {
    }
}
