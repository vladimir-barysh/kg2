import java.util.Locale;

public class Vec3 {
    double x, y, z;
    Vec3(double x, double y, double z){ this.x=x; this.y=y; this.z=z; }
    Vec3 add(Vec3 o){ return new Vec3(x+o.x, y+o.y, z+o.z); }
    Vec3 sub(Vec3 o){ return new Vec3(x-o.x, y-o.y, z-o.z); }
    Vec3 mul(double s){ return new Vec3(x*s, y*s, z*s); }
    double dot(Vec3 o){ return x*o.x + y*o.y + z*o.z; }
    Vec3 cross(Vec3 o){ return new Vec3(y*o.z - z*o.y, z*o.x - x*o.z, x*o.y - y*o.x); }
    double len(){ return Math.sqrt(x*x+y*y+z*z); }
    Vec3 normalized(){ double L=len(); return L==0? new Vec3(0,0,0): new Vec3(x/L,y/L,z/L); }
    @Override public String toString(){ return String.format(Locale.US,"(%.3f, %.3f, %.3f)",x,y,z); }
}
