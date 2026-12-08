public final class Rule {
    public static void main(String[] args) {
        if(args.length!=1 || !args[0].matches("[0-9]{4}"))
            throw new IllegalArgumentException("Expected 4 ASCII digits");
        int cents=Integer.parseInt(args[0]);
        System.out.println(cents>1000?"REVIEW":"AUTO");
    }
}
