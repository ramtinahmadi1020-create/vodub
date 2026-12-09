package com.app.vidubl;

import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.regex.Pattern;

final class SubtitleFiles {
    static final int MAX=8*1024*1024;
    private static final Charset UTF8=StandardCharsets.UTF_8;
    private static final String CP1256="\u20ac\u067e\u201a\u0192\u201e\u2026\u2020\u2021\u02c6\u2030\u0679\u2039\u0152\u0686\u0698\u0688"
            + "\u06af\u2018\u2019\u201c\u201d\u2022\u2013\u2014\u06a9\u2122\u0691\u203a\u0153\u200c\u200d\u06ba"
            + "\u00a0\u060c\u00a2\u00a3\u00a4\u00a5\u00a6\u00a7\u00a8\u00a9\u06be\u00ab\u00ac\u00ad\u00ae\u00af"
            + "\u00b0\u00b1\u00b2\u00b3\u00b4\u00b5\u00b6\u00b7\u00b8\u00b9\u061b\u00bb\u00bc\u00bd\u00be\u061f"
            + "\u06c1\u0621\u0622\u0623\u0624\u0625\u0626\u0627\u0628\u0629\u062a\u062b\u062c\u062d\u062e\u062f"
            + "\u0630\u0631\u0632\u0633\u0634\u0635\u0636\u00d7\u0637\u0638\u0639\u063a\u0640\u0641\u0642\u0643"
            + "\u00e0\u0644\u00e2\u0645\u0646\u0647\u0648\u00e7\u00e8\u00e9\u00ea\u00eb\u0649\u064a\u00ee\u00ef"
            + "\u064b\u064c\u064d\u064e\u00f4\u064f\u0650\u00f7\u0651\u00f9\u0652\u00fb\u00fc\u200e\u200f\u06d2";
    private static final Pattern TIMING=Pattern.compile("(?m)^\\s*\\d{1,3}:\\d{2}(?::\\d{2})?[,.]\\d{3}\\s+-->\\s+\\d{1,3}:\\d{2}(?::\\d{2})?[,.]\\d{3}.*$");
    static final class Document {
        final byte[] data; final String type;
        Document(String text,String type){this.data=text.getBytes(UTF8);this.type=type;}
    }
    static Document read(InputStream in) throws IOException {
        if(in==null)throw new IOException("Cannot open subtitle");
        ByteArrayOutputStream out=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int r;
        while((r=in.read(buf))!=-1){if(out.size()+r>MAX)throw new IOException("Subtitle too large");out.write(buf,0,r);}
        byte[] b=out.toByteArray(); String text;
        if(b.length>=2&&((b[0]==(byte)0xff&&b[1]==(byte)0xfe)||(b[0]==(byte)0xfe&&b[1]==(byte)0xff)))text=new String(b,StandardCharsets.UTF_16);
        else try{text=UTF8.newDecoder().decode(ByteBuffer.wrap(b)).toString();}
        catch(CharacterCodingException e){StringBuilder decoded=new StringBuilder(b.length);for(byte value:b){int i=value&255;decoded.append(i<128?(char)i:CP1256.charAt(i-128));}text=decoded.toString();}
        if(text.startsWith("\uFEFF"))text=text.substring(1);
        text=text.replace("\r\n","\n").replace('\r','\n');
        String trimmed=text.trim();
        if(trimmed.startsWith("WEBVTT")&&TIMING.matcher(trimmed).find())return new Document(trimmed+"\n","text/vtt");
        if(text.contains("[Events]") && text.contains("Dialogue:"))return new Document(text,"text/x-ssa");
        if(TIMING.matcher(text).find())return new Document(text,"application/x-subrip");
        throw new IOException("Unsupported or empty subtitle");
    }
    static String speech(String text){
        String s=text.replace('ي','ی').replace('ك','ک').replace('\u200c',' ').replace('،', ',').replace('؟', '?').replace('؛', ';').replaceAll("\\.{3,}", "…").replaceAll("[\\s\\p{Z}]+"," ").trim();
        boolean persian=false;
        for(int i=0;i<s.length();i++)if(Character.isLetter(s.charAt(i))&&Character.UnicodeBlock.of(s.charAt(i))==Character.UnicodeBlock.ARABIC){persian=true;break;}
        if(!persian)return "";
        return s.length() <= 2400 ? s : s.substring(0, 2400).replaceFirst("\\s+\\S*$", "");
    }
}
