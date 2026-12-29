package io.meztking.winpocket;
class Smoke {
    public static void main(String[] args)throws Exception{
        try(Rfb r=new Rfb()){
            r.run(new java.io.BufferedReader(new java.io.InputStreamReader(System.in)).readLine(),(w,h,p)->{
                if(w*h!=p.length)throw new AssertionError();
                try{
                    r.pointer(10,10,0);r.key(32,true);r.key(32,false);
                    System.out.println("Authenticated, received frame and sent input "+w+"x"+h);
                    System.exit(0);
                }catch(Exception e){throw new RuntimeException(e);}
            });
        }
    }
}
