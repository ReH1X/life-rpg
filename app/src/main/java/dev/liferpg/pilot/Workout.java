package dev.liferpg.pilot;

public final class Workout {
    public final int total, best;
    public final String sets;
    public Workout(String input) {
        String s = input.trim();
        if (s.length()>250 || !s.matches("[0-9]{1,3}(?:[ +;]+[0-9]{1,3})*"))
            throw new IllegalArgumentException("Нужны целые числа через пробел или плюс");
        int sum=0, max=0;
        sets=s.replaceAll("[ +;]+"," + ");
        for (String part : s.split("[ +;]+")) {
            int n=Integer.parseInt(part);
            if(n==0) throw new IllegalArgumentException("В подходе нужен хотя бы один повтор");
            sum+=n;
            max=Math.max(max,n);
        }
        total=sum;
        best=max;
    }
    public static int next(int start,int best) {
        return best>=20 ? 0 : Math.min(20,start+5*((best-start)/5+1));
    }
}
