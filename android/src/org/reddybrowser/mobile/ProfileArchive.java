package org.reddybrowser.mobile;

import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.*;
import javax.crypto.spec.*;

/** Explicit portable fields only. Never deserialize objects or raw preferences. */
public final class ProfileArchive {
    private static final int MAX=6*1024*1024;
    private static final byte[] HEADER="ReddyBackup1".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] LINKS="ReddyLinks01".getBytes(StandardCharsets.US_ASCII);
    public boolean linksOnly;
    public final Set<String> links=new HashSet<>();
    public final Map<String,String> folders=new HashMap<>();
    public String tabs="",study="",history="",engine="DUCK";
    public boolean motion=true,energy=false;
    public int zoom=100,wall=0;

    private static Cipher cipher(int mode,char[] password,byte[] salt,byte[] iv,byte[] aad) throws Exception {
        PBEKeySpec spec=new PBEKeySpec(password,salt,600000,256);
        try {
            byte[] key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
            c.init(mode,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));
            Arrays.fill(key,(byte)0);
            c.updateAAD(aad);
            return c;
        } finally { spec.clearPassword(); }
    }
    private static void put(DataOutputStream out,String text) throws IOException {
        byte[] b=text.getBytes(StandardCharsets.UTF_8);
        if(b.length>MAX-out.size()-64)throw new IOException();
        out.writeInt(b.length);
        out.write(b);
    }
    private static String get(DataInputStream in) throws IOException {
        int n=in.readInt();
        if(n<0 || n>in.available())throw new IOException();
        byte[] b=new byte[n];
        in.readFully(b);
        return new String(b,StandardCharsets.UTF_8);
    }
    public byte[] seal(char[] password) throws Exception {
        if(password.length<12 || links.size()>5000)throw new IOException();
        ByteArrayOutputStream plain=new ByteArrayOutputStream();
        DataOutputStream d=new DataOutputStream(plain);
        d.writeInt(links.size());
        for(String url:links){
            put(d,url);
            put(d,folders.getOrDefault(url,""));
        }
        put(d,tabs); put(d,study); put(d,history); put(d,engine);
        d.writeBoolean(motion); d.writeBoolean(energy); d.writeInt(zoom); d.writeInt(wall);
        byte[] salt=new byte[16],iv=new byte[12];
        SecureRandom random=new SecureRandom();
        random.nextBytes(salt); random.nextBytes(iv);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        out.write(HEADER);out.write(salt);out.write(iv);
        if(plain.size()>MAX-HEADER.length-salt.length-iv.length-16)throw new IOException("Archive too large");
        out.write(cipher(Cipher.ENCRYPT_MODE,password,salt,iv,HEADER).doFinal(plain.toByteArray()));
        return out.toByteArray();
    }
    public static ProfileArchive open(InputStream input,char[] password) throws Exception {
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        byte[] chunk=new byte[16384];
        for(int n;(n=input.read(chunk))!=-1;){
            if(buffer.size()+n>MAX)throw new IOException();
            buffer.write(chunk,0,n);
        }
        DataInputStream raw=new DataInputStream(new ByteArrayInputStream(buffer.toByteArray()));
        byte[] header=new byte[HEADER.length],salt=new byte[16],iv=new byte[12];
        raw.readFully(header);
        if(!Arrays.equals(header,HEADER) && !Arrays.equals(header,LINKS))throw new IOException();
        raw.readFully(salt);raw.readFully(iv);
        byte[] body=new byte[raw.available()];
        raw.readFully(body);
        byte[] plain=cipher(Cipher.DECRYPT_MODE,password,salt,iv,header).doFinal(body);
        DataInputStream d=new DataInputStream(new ByteArrayInputStream(plain));
        ProfileArchive a=new ProfileArchive();
        a.linksOnly=Arrays.equals(header,LINKS);
        int count=d.readInt();
        if(count<0 || count>5000)throw new IOException();
        for(int i=0;i<count;i++){
            String url=get(d),name=LibraryData.name(get(d));
            if(!Navigation.allowed(url))throw new IOException();
            a.links.add(url);
            if(!name.isEmpty())a.folders.put(url,name);
        }
        Session session=Session.read(get(d));
        a.tabs=Session.write(session.urls,session.selected,session.groups,session.pinned);
        a.study=StudyData.write(false,StudyData.read(false,get(d)));
        a.history=String.join("\n",LibraryData.read(get(d)));
        a.engine=Navigation.Engine.from(get(d)).name();
        a.motion=d.readBoolean(); a.energy=d.readBoolean(); a.zoom=d.readInt(); a.wall=d.readInt();
        if(d.available()!=0 || a.wall<0 || a.wall>2 || a.zoom<80 || a.zoom>200)throw new IOException();
        return a;
    }
}
