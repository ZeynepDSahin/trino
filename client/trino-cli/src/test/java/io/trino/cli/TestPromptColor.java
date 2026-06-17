/*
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
package io.trino.cli;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Reproduction proof for issue "Improve CLI prompt color on dark terminal background".
 * <p>
 * The CLI prompt is styled in {@link InputReader#colored(String)} with
 * {@code DEFAULT.foreground(BRIGHT)}. In jline {@code AttributedStyle.BRIGHT == 8},
 * which is ANSI color index 8 ("bright black" / dark gray), emitted as the SGR escape
 * {@code ESC[90m}. Dark-gray text on a dark terminal background has poor contrast.
 * <p>
 * This test invokes the real (private) {@code colored} method via reflection and asserts
 * that the prompt is emitted with the low-contrast gray escape. The test PASSES today,
 * documenting the current behavior as proof of the issue.
 */
public class TestPromptColor
{
    private static final char ESC = (char) 27;
    // ESC + "[90m": SGR 90 = "bright black" foreground == dark gray, the cause of the poor contrast.
    private static final String GRAY_FOREGROUND = ESC + "[90m";

    @Test
    public void testPromptUsesLowContrastGrayOnDarkBackground()
            throws Exception
    {
        String prompt = colored("trino> ");

        // The prompt opens with the dark-gray foreground escape -> poor contrast on dark backgrounds.
        assertThat(prompt)
                .as("CLI prompt is rendered in dark gray (ESC[90m), which has poor contrast on dark backgrounds")
                .startsWith(GRAY_FOREGROUND)
                .contains("trino> ");
    }

    private static String colored(String value)
            throws Exception
    {
        Method method = InputReader.class.getDeclaredMethod("colored", String.class);
        method.setAccessible(true);
        return (String) method.invoke(null, value);
    }
}
