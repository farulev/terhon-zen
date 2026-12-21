package com.phoneuse.organism

import org.junit.Test
import org.junit.Assert.assertEquals

class ImageRoutingTest {
    @Test fun openVocabulary(){
        assertEquals("Generate biorobot",true,GeneratedImages.isRequest("Generate biorobot"))
        assertEquals("Generate Crocodile",true,GeneratedImages.isRequest("Generate Crocodile"))
        assertEquals("Draw Bird use Flux",true,GeneratedImages.isRequest("Draw Bird use Flux"))
        assertEquals("Generate a futuristic biomechanical creature",true,GeneratedImages.isRequest("Generate a futuristic biomechanical creature"))
        assertEquals("Generate a nebula",true,GeneratedImages.isRequest("Generate a nebula"))
        assertEquals("Chat: Generate biorobot",true,GeneratedImages.isRequest("Chat: Generate biorobot"))
        assertEquals("Сгенерируй биоробота",true,GeneratedImages.isRequest("Сгенерируй биоробота"))
        assertEquals("Нарисуй фантастическое существо",true,GeneratedImages.isRequest("Нарисуй фантастическое существо"))
        assertEquals("Generate Python code",false,GeneratedImages.isRequest("Generate Python code"))
        assertEquals("Generate a random number",false,GeneratedImages.isRequest("Generate a random number"))
        assertEquals("Generate a text message",false,GeneratedImages.isRequest("Generate a text message"))
        assertEquals("Generate a spreadsheet",false,GeneratedImages.isRequest("Generate a spreadsheet"))
        assertEquals("Generate a Python script",false,GeneratedImages.isRequest("Generate a Python script"))
        assertEquals("Generate a poem",false,GeneratedImages.isRequest("Generate a poem"))
        assertEquals("Сгенерируй код",false,GeneratedImages.isRequest("Сгенерируй код"))
        assertEquals("How do I generate an image?",false,GeneratedImages.isRequest("How do I generate an image?"))
    }
}
