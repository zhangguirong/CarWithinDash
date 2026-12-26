package com.example.carwithin;

import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;

/** Independently implemented from the Android TL-DASH-V2 wire capture. */
public final class TailingProtocol {
    private TailingProtocol() {}

    /* ===== 握手帧全量日志（抓包排障用，TAG=CW_FRAME）=====
     * 默认开启。抓完日志后把 dumpFrames 改成 false 重新编译即可关闭。
     * TX=手机发给车机，RX=车机发给手机。可 adb logcat -s CW_FRAME:I 单独抓取。
     */
    public static volatile boolean dumpFrames = true;
    private static final String LOG_TAG = "CW_FRAME";
    private static String preview(byte[] payload) {
        if (payload == null || payload.length == 0) return "";
        String raw = new String(payload, StandardCharsets.UTF_8);
        boolean printable = true;
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if ((c < 32 && c != '\n' && c != '\r' && c != '\t') || c == 65535) { printable = false; break; }
        }
        if (printable) return "json=" + raw;
        StringBuilder sb = new StringBuilder("hex=");
        for (int i = 0; i < Math.min(payload.length, 96); i++) sb.append(String.format("%02x", payload[i] & 255));
        if (payload.length > 96) sb.append("...(").append(payload.length).append("B)");
        return sb.toString();
    }
    private static void dump(String dir, String kind, int command, int id, byte[] payload) {
        if (!dumpFrames) return;
        try {
            android.util.Log.i(LOG_TAG, dir + " " + kind + " cmd=0x" + Integer.toHexString(command)
                    + " id=" + id + " len=" + (payload == null ? 0 : payload.length) + " " + preview(payload));
        } catch (Throwable ignored) {}
    }
    public record Message(int command,int id,byte[] payload) {}
    public record Auxiliary(int command,int token,byte[] payload) {}
    public static Auxiliary readAuxiliary(InputStream in)throws IOException {
        ByteBuffer b=ByteBuffer.wrap(exact(in,8)).order(ByteOrder.LITTLE_ENDIAN);
        int command=b.getShort()&65535,size=b.getShort()&65535,token=b.getInt();
        if(size>8192)throw new IOException("台铃配套帧超出支持长度");
        byte[] axPayload=exact(in,size);
        dump("RX","AUX",command,token,axPayload);
        return new Auxiliary(command,token,axPayload);
    }
    public static byte[] auxiliary(int command,int token,byte[] payload) {
        int size=payload==null?0:payload.length;
        if(size>8192)throw new IllegalArgumentException("配套帧过长");
        dump("TX","AUX",command,token,payload);
        ByteBuffer b=ByteBuffer.allocate(8+size).order(ByteOrder.LITTLE_ENDIAN).putShort((short)command).putShort((short)size).putInt(token);
        if(size>0)b.put(payload);return b.array();
    }
    static String jsonText(byte[] payload, boolean allowTrailingNul) {
        int end = payload.length;
        if (allowTrailingNul) {
            while (end > 0 && payload[end - 1] == 0) end--;
        }
        return new String(payload, 0, end, StandardCharsets.UTF_8);
    }
    public static byte[] message(int command,String json) {
        return message(command,0,json);
    }
    static byte[] message(int command,int id,String json) {
        byte[] payload=json==null?new byte[0]:json.getBytes(StandardCharsets.UTF_8);
        return messageBytes(command,id,payload);
    }
    static byte[] messageBytes(int command,int id,byte[] payload) {
        byte[] body=payload==null?new byte[0]:payload;
        dump("TX","CTRL",command,id,body);
        int size=16+body.length;
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).putInt(command).putInt(size)
                .putInt(command^size).putInt(id).put(body).array();
    }
    public static Message read(InputStream in)throws IOException {
        return read(in,false);
    }
    static Message read(InputStream in,boolean allowInstrumentTag)throws IOException {
        byte[] h=exact(in,16);ByteBuffer b=ByteBuffer.wrap(h).order(ByteOrder.LITTLE_ENDIAN);
        int command=b.getInt(),size=b.getInt(),check=b.getInt(),reserved=b.getInt();
        if(size<16||size>65536||check!=(command^size)||(!allowInstrumentTag&&reserved!=0))
            throw new IOException("PXC 控制帧格式不匹配，命令 0x"+Integer.toHexString(command));
        byte[] ctlPayload=exact(in,size-16);
        dump("RX","CTRL",command,reserved,ctlPayload);
        return new Message(command,reserved,ctlPayload);
    }
    public static byte[] exact(InputStream in,int size)throws IOException {
        byte[] b=new byte[size];int offset=0;
        while(offset<size){int n=in.read(b,offset,size-offset);if(n<0)throw new EOFException("对端已关闭连接");offset+=n;}
        return b;
    }
    public static void writeJpeg(OutputStream out,byte[] jpeg)throws IOException {
        if(jpeg.length<4||jpeg[0]!=(byte)255||jpeg[1]!=(byte)216||jpeg[jpeg.length-2]!=(byte)255||jpeg[jpeg.length-1]!=(byte)217)
            throw new IOException("JPEG帧不完整");
        out.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(jpeg.length).array());out.write(jpeg);out.flush();
    }
    public static boolean feedback(byte[] b){return b.length==8&&ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).getLong()==0x72;}
    public static int auxiliarySize(byte[] head)throws IOException {
        if(head.length!=8)throw new IOException("台铃配套通道头部长度不符");
        ByteBuffer h=ByteBuffer.wrap(head).order(ByteOrder.LITTLE_ENDIAN);int packed=h.getInt(),reserved=h.getInt(),size=packed>>>16;
        if((packed&65535)!=16||reserved!=0||size<32||size>4096)throw new IOException("台铃配套通道头部与协议不符");
        return size;
    }
}
