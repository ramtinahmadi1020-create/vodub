package com.app.vidubl;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Streaming extractor for uncompressed, non-laced Matroska UTF-8 and ASS/SSA text tracks. */
final class MkvSubtitles {
    private static final long UNKNOWN=Long.MAX_VALUE;
    private final DataInputStream in;
    private long at, scale=1_000_000;
    private Track selected;
    private final List<Line> lines=new ArrayList<>();
    private int textBytes;
    private MkvSubtitles(InputStream in){this.in=new DataInputStream(new BufferedInputStream(in,65536));}
    static byte[] extract(InputStream in)throws IOException {
        if(in==null)throw new IOException("Cannot open MKV");
        return new MkvSubtitles(in).read();
    }
    private static final class Track {
        long id,type;String lang="und",codec="";boolean encoded;
        int rank(){return Arrays.asList("fa","fas","per","pes").contains(lang)||lang.startsWith("fa-")?3:lang.equals("und")?2:1;}
    }
    private static final class Line { final long start,duration;final String text;Line(long s,long d,String t){start=s;duration=d;text=t;} }
    private static final class Element {final long id,end;Element(long id,long end){this.id=id;this.end=end;} }
    private int next()throws IOException{int value=in.readUnsignedByte();at++;return value;}
    private long vint(int first,boolean id)throws IOException{
        int mask=128,len=1;while(mask!=0&&(first&mask)==0){mask>>=1;len++;}
        if(mask==0||(id&&len>4))throw new IOException("Invalid EBML integer");
        long value=id?first:first&(mask-1);for(int i=1;i<len;i++)value=(value<<8)|next();
        return !id&&value==((1L<<(7*len))-1)?UNKNOWN:value;
    }
    private Element element(long parent)throws IOException{
        if(at==parent)return null;
        int first=in.read();if(first<0){if(parent==UNKNOWN)return null;throw new EOFException();}at++;
        long id=vint(first,true), size=vint(next(),false);
        if(at>parent || (size!=UNKNOWN&&size>parent-at))throw new IOException("Bad EBML size");
        return new Element(id,size==UNKNOWN?parent:at+size);
    }
    private void skip(long end)throws IOException{
        if(end==UNKNOWN||end<at)throw new IOException("Unknown element size");
        while(at<end){long n=in.skip(end-at);if(n<=0)next();else at+=n;}
    }
    private byte[] bytes(long end,int max)throws IOException{
        long n=end-at;if(n<0||n>max)throw new IOException("Oversized EBML value");byte[] b=new byte[(int)n];in.readFully(b);at+=n;return b;
    }
    private String str(long end)throws IOException{return new String(bytes(end,65536),StandardCharsets.UTF_8);}
    private long uint(long end)throws IOException{if(end-at<1||end-at>8)throw new IOException("Bad integer size");long n=0;while(at<end)n=(n<<8)|next();if(n<0)throw new IOException("Bad integer");return n;}
    private byte[] read()throws IOException{
        Element header=element(UNKNOWN);if(header==null||header.id!=0x1a45dfa3)throw new IOException("Not Matroska");skip(header.end);
        Element e;while((e=element(UNKNOWN))!=null){
            if(e.id==0x18538067){segment(e.end);break;}skip(e.end);
        }
        if(lines.isEmpty())throw new IOException("No extractable subtitle");
        Collections.sort(lines,new Comparator<Line>(){public int compare(Line a,Line b){return Long.compare(a.start,b.start);}});StringBuilder srt=new StringBuilder();
        for(int i=0;i<lines.size();i++){
            Line l=lines.get(i);long start=millis(l.start), end=l.duration>0?start+millis(l.duration):start+3000;
            if(l.duration<=0&&i+1<lines.size())end=Math.min(end,millis(lines.get(i+1).start));
            srt.append(i+1).append('\n').append(time(start)).append(" --> ").append(time(Math.max(start+1,end))).append('\n').append(l.text).append("\n\n");
        }
        byte[] data=srt.toString().getBytes(StandardCharsets.UTF_8);if(data.length>SubtitleFiles.MAX)throw new IOException("Subtitle too large");return data;
    }
    private long millis(long ticks)throws IOException{if(ticks<0||ticks>Long.MAX_VALUE/scale)throw new IOException("Bad timestamp");long ms=ticks*scale/1_000_000;if(ms>360_000_000)throw new IOException("Timestamp out of range");return ms;}
    private static String time(long ms){return String.format(Locale.ROOT,"%02d:%02d:%02d,%03d",ms/3600000,ms/60000%60,ms/1000%60,ms%1000);}
    private void segment(long end)throws IOException{
        Element e;while((e=element(end))!=null){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(e.id==0x1549a966){Element x;while((x=element(e.end))!=null){if(x.id==0x2ad7b1){scale=uint(x.end);if(scale==0)throw new IOException("Bad timecode scale");}else skip(x.end);}}
            else if(e.id==0x1654ae6b)tracks(e.end);
            else if(e.id==0x1f43b675&&selected!=null)cluster(e.end);
            else skip(e.end);
        }
    }
    private void tracks(long end)throws IOException{
        Element e;while((e=element(end))!=null){
            if(e.id!=0xae){skip(e.end);continue;}Track t=new Track();Element x;
            while((x=element(e.end))!=null){
                if(x.id==0xd7)t.id=uint(x.end);else if(x.id==0x83)t.type=uint(x.end);else if(x.id==0x86)t.codec=str(x.end);
                else if(x.id==0x22b59c||x.id==0x22b59d)t.lang=str(x.end).toLowerCase(Locale.ROOT);
                else{if(x.id==0x6d80)t.encoded=true;skip(x.end);}
            }
            if(t.id>0&&t.type==17&&!t.encoded&&Arrays.asList("S_TEXT/UTF8","S_TEXT/ASS","S_TEXT/SSA").contains(t.codec)&&(selected==null||t.rank()>selected.rank()))selected=t;
        }
    }
    private void cluster(long end)throws IOException{
        long base=0;Element e;while((e=element(end))!=null){
            if(e.id==0xe7)base=uint(e.end);
            else if(e.id==0xa3)add(block(e.end,base),0);
            else if(e.id==0xa0){Line line=null;long duration=0;Element x;while((x=element(e.end))!=null){if(x.id==0xa1)line=block(x.end,base);else if(x.id==0x9b)duration=uint(x.end);else skip(x.end);}add(line,duration);}
            else skip(e.end);
        }
    }
    private Line block(long end,long base)throws IOException{
        if(end-at<4)throw new IOException("Short Matroska block");long track=vint(next(),false);
        if(track!=selected.id){skip(end);return null;}
        if(end-at<3)throw new IOException("Short subtitle block");short offset=(short)((next()<<8)|next());int flags=next();
        if((flags&6)!=0){skip(end);return null;}
        String text=str(end);
        if(!selected.codec.equals("S_TEXT/UTF8")){
            String[] fields=text.split(",",9);if(fields.length<9)return null;
            text=fields[8].replaceAll("\\{[^}]*}","").replace("\\N","\n").replace("\\n","\n").replace("\\h"," ");
        }
        text=text.replace("\r\n","\n").replace('\r','\n').trim().replaceAll("\\n{2,}","\n");
        return text.isEmpty()?null:new Line(Math.max(0,base+offset),0,text);
    }
    private void add(Line l,long duration)throws IOException{if(l!=null){textBytes+=l.text.getBytes(StandardCharsets.UTF_8).length;if(lines.size()>=50000||textBytes>SubtitleFiles.MAX)throw new IOException("Subtitle too large");lines.add(new Line(l.start,duration,l.text));}}
}
