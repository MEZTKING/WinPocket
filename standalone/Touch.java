package io.meztking.winpocket;
final class Touch {
    static float scale(float pos,int view,int guest){return pos*guest/Math.max(1,view);}
    static int clamp(int x,int max){return Math.max(0,Math.min(max-1,x));}
    static int key(String s){
        String[] names={"Esc","Tab","Enter","Space","⌫","Del","←","↑","→","↓","Home","End","PgUp","PgDn","Ins","Caps","Win","Ctrl","Alt","Shift"};
        int[] codes={0xff1b,0xff09,0xff0d,32,0xff08,0xffff,0xff51,0xff52,0xff53,0xff54,0xff50,0xff57,0xff55,0xff56,0xff63,0xffe5,0xffeb,0xffe3,0xffe9,0xffe1};
        for(int i=0;i<names.length;i++)if(s.equals(names[i]))return codes[i];
        if(s.matches("F([1-9]|1[012])"))return 0xffbd+Integer.parseInt(s.substring(1));
        return s.charAt(0);
    }
    static int[] chord(int mods,int key){
        int[] keys=new int[Integer.bitCount(mods)+1];int n=0;
        int[] code={0xffe1,0xffe3,0xffe9,0xffeb};
        for(int i=0;i<4;i++)if((mods&(1<<i))!=0)keys[n++]=code[i];
        keys[n]=key;return keys;
    }
}
