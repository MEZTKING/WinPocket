package io.meztking.winpocket;

// Android physical key codes mapped to unshifted X11 keysyms. Modifiers travel separately.
final class DesktopInput {
    static int key(int c){
        if(c>=29&&c<=54)return 'a'+c-29;
        if(c>=7&&c<=16)return '0'+c-7;
        if(c>=131&&c<=142)return 0xffbe+c-131;
        if(c>=144&&c<=153)return 0xffb0+c-144;
        switch(c){
            case 19:return 0xff52;case 20:return 0xff54;case 21:return 0xff51;case 22:return 0xff53;
            case 55:return ',';case 56:return '.';case 57:return 0xffe9;case 58:return 0xffea;
            case 59:return 0xffe1;case 60:return 0xffe2;case 61:return 0xff09;case 62:return 32;
            case 66:return 0xff0d;case 67:return 0xff08;case 68:return 96;
            case 69:return '-';case 70:return '=';case 71:return '[';case 72:return ']';
            case 73:return 92;case 74:return 59;case 75:return 39;case 76:return '/';
            case 92:return 0xff55;case 93:return 0xff56;case 111:return 0xff1b;case 112:return 0xffff;
            case 113:return 0xffe3;case 114:return 0xffe4;case 115:return 0xffe5;case 116:return 0xff14;
            case 117:return 0xffeb;case 118:return 0xffec;case 120:return 0xff61;case 121:return 0xff13;
            case 122:return 0xff50;case 123:return 0xff57;case 124:return 0xff63;case 143:return 0xff7f;
            case 154:return 0xffaf;case 155:return 0xffaa;case 156:return 0xffad;case 157:return 0xffab;
            case 158:return 0xffae;case 160:return 0xff8d;default:return 0;
        }
    }
    static int buttons(int state){return (state&1)|((state&2)<<1)|((state&4)>>1);}
    static int scroll(float delta){
        if(delta==0)return 0;
        return (delta>0?1:-1)*Math.min(8,Math.max(1,Math.round(Math.abs(delta))));
    }
}
