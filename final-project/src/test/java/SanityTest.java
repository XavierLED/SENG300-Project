import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
/**
 * Class for basic sanity tests to view the surefire-report output
 * SanityTest
 */
public class SanityTest {
    /**
     * Test designed to always succeed
     */
    @Test 
    public void succeedTest(){
        assertFalse(false);
    }
}
