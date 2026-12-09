package com.app.vidubl;

import java.io.*;
import java.nio.charset.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SubtitlesTest {
    private static final String SRT="1\r\n00:00:01,000 --> 00:00:04,000\r\nسلام دنیا\r\n";
    private SubtitleFiles.Document parse(String text,Charset charset)throws Exception{return SubtitleFiles.read(new ByteArrayInputStream(text.getBytes(charset)));}
    @Test public void readsPersianInCommonEncodings()throws Exception{
        for(Charset cs:new Charset[]{StandardCharsets.UTF_8,StandardCharsets.UTF_16}){
            SubtitleFiles.Document doc=parse(SRT,cs);assertEquals("application/x-subrip",doc.type);assertTrue(new String(doc.data,StandardCharsets.UTF_8).contains("سلام دنیا"));
        }
    }
    @Test public void readsWindows1256Fixture()throws Exception{
        try(InputStream in=getClass().getResourceAsStream("/persian-cp1256.srt")){assertTrue(new String(SubtitleFiles.read(in).data,StandardCharsets.UTF_8).contains("سلام جهان"));}
    }
    @Test public void stripsBomAndRecognizesVtt()throws Exception{assertEquals("text/vtt",parse("\ufeffWEBVTT\n\n00:01.000 --> 00:02.000\nسلام",StandardCharsets.UTF_8).type);}
    @Test public void recognizesAss()throws Exception{assertEquals("text/x-ssa",parse("[Events]\nDialogue: 0,0:00:01.00,0:00:02.00,Default,,0,0,0,,سلام",StandardCharsets.UTF_8).type);}
    @Test(expected=IOException.class) public void rejectsGarbage()throws Exception{parse("سلام بدون زمان",StandardCharsets.UTF_8);}
    @Test(expected=IOException.class) public void rejectsOversize()throws Exception{SubtitleFiles.read(new ByteArrayInputStream(new byte[SubtitleFiles.MAX+1]));}
    @Test public void normalizesSpeech(){assertEquals("یک جمله فارسی",SubtitleFiles.speech(" يك\nجمله فارسي "));assertEquals("",SubtitleFiles.speech("English only"));}
    @Test public void preservesPersianProsodyMarkers(){
        assertEquals("سلام, خوبی? بله! صبر کن… بعد: برو.", SubtitleFiles.speech("سلام، خوبی؟ بله! صبر کن... بعد: برو."));
    }
    @Test public void doesNotCutNormalLongSubtitles(){
        StringBuilder line = new StringBuilder("سلام");
        for (int i=0; i<100; i++) line.append(" ادامه");
        assertEquals(line.toString(), SubtitleFiles.speech(line.toString()));
    }
}
