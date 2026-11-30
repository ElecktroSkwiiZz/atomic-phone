package com.jbatomic.phone;
final class RecordingNames {
    static boolean isAudio(String s){return s!=null&&!s.contains("/")&&!s.contains("\\")&&!s.startsWith(".")&&(s.endsWith(".wav")||s.endsWith(".m4a"));}
    static String extension(String s){if(!isAudio(s))throw new IllegalArgumentException("Invalid audio file");return s.substring(s.lastIndexOf('.'));}
    static String stem(String s){return s.substring(0,s.length()-extension(s).length());}
    static String renamed(String old,String proposed){
        String ext=extension(old),n=proposed==null?"":proposed.trim();
        if(n.toLowerCase(java.util.Locale.ROOT).endsWith(ext))n=n.substring(0,n.length()-ext.length()).trim();
        if(n.isEmpty()||n.startsWith(".")||n.length()>120||n.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>240||n.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*"))throw new IllegalArgumentException("Invalid name");
        return n+ext;
    }
}
