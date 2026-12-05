package id.shisen.app.util;

import id.shisen.app.data.subtitle.GtxTranslator;
import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.*;

public class LocaleHelperTest {

    @Test
    public void testLanguageConstants() {
        assertEquals("in", LocaleHelper.LANG_ID);
        assertEquals("en", LocaleHelper.LANG_EN);
        assertEquals("ja", LocaleHelper.LANG_JA);
        assertEquals("es", LocaleHelper.LANG_ES);
    }

    @Test
    public void testDefaultLanguageWithoutContext() {
        assertEquals(LocaleHelper.LANG_ID, LocaleHelper.getLanguage(null));
    }

    @Test
    public void testSetLocaleNullContextSafe() {
        assertNull(LocaleHelper.setLocale(null, LocaleHelper.LANG_JA));
    }

    @Test
    public void testGtxTargetLangMapping() {
        assertEquals("id", GtxTranslator.toGtxTargetLang(LocaleHelper.LANG_ID));
        assertEquals("en", GtxTranslator.toGtxTargetLang(LocaleHelper.LANG_EN));
        assertEquals("ja", GtxTranslator.toGtxTargetLang(LocaleHelper.LANG_JA));
        assertEquals("es", GtxTranslator.toGtxTargetLang(LocaleHelper.LANG_ES));
        assertEquals("id", GtxTranslator.toGtxTargetLang(null));
        assertEquals("id", GtxTranslator.toGtxTargetLang("unknown"));
    }
}
