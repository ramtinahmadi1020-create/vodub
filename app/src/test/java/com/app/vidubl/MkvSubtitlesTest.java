package com.app.vidubl;

import java.io.*;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class MkvSubtitlesTest {
    @Test public void exportsPersianTrackAndPreservesTiming()throws Exception{
        try(InputStream in=getClass().getResourceAsStream("/multilingual.mkv")){
            String srt=new String(MkvSubtitles.extract(in),StandardCharsets.UTF_8);
            assertTrue(srt.contains("00:00:00,250 --> 00:00:01,250\nسلام دنیا"));
            assertTrue(srt.contains("00:00:01,400 --> 00:00:01,900\nزیرنویس فارسی"));
            assertFalse(srt.contains("Other track"));
        }
    }
    @Test(expected=IOException.class) public void rejectsMissingTrack()throws Exception{
        try(InputStream in=getClass().getResourceAsStream("/no-subtitle.mkv")){MkvSubtitles.extract(in);}
    }
    @Test(expected=IOException.class) public void rejectsTruncatedEbml()throws Exception{
        MkvSubtitles.extract(new ByteArrayInputStream(new byte[]{0x1a,0x45,(byte)0xdf,(byte)0xa3,(byte)0xff}));
    }
}
