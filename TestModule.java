import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

public class TestModule {
    @Test
    void copyingPreservesModuleIdentityAndDoesNotCopyGrade() {
        Module template = new Module("CS1101", "Games");
        Module copy = template.copy();

        copy.setGrade(Grade.A1);

        assertEquals(Grade.A1, copy.getGrade(), "module grade was not set");
        assertNull(template.getGrade(), "copying should preserve template grade state");
        assertEquals(template.getCode(), copy.getCode(),
                "module copy should preserve the module code");
        assertEquals(template.getName(), copy.getName(),
                "module copy should preserve the module name");
    }
}
