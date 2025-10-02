import java.util.Arrays;

public class Mat4 {
    double[] m = new double[16];
    Mat4(){ setIdentity(); }
    static Mat4 identity(){ return new Mat4().setIdentity(); }
    Mat4 setIdentity(){ Arrays.fill(m,0); m[0]=m[5]=m[10]=m[15]=1; return this; }

    static Mat4 translation(double tx, double ty, double tz){
        Mat4 r = identity(); r.m[12]=tx; r.m[13]=ty; r.m[14]=tz; return r;
    }
    static Mat4 scale(double sx,double sy,double sz){
        Mat4 r = new Mat4(); r.m[0]=sx; r.m[5]=sy; r.m[10]=sz; r.m[15]=1; return r;
    }
    static Mat4 rotationX(double a){
        double c=Math.cos(a), s=Math.sin(a);
        Mat4 r=identity();
        r.m[5]=c;
        r.m[6]=s;
        r.m[9]=-s;
        r.m[10]=c;
        return r;
    }
    static Mat4 rotationY(double a){
        double c=Math.cos(a), s=Math.sin(a);
        Mat4 r=identity();
        r.m[0]=c;
        r.m[2]=-s;
        r.m[8]=s;
        r.m[10]=c;
        return r;
    }
    static Mat4 rotationZ(double a){
        double c=Math.cos(a), s=Math.sin(a);
        Mat4 r=identity();
        r.m[0]=c;
        r.m[1]=s;
        r.m[4]=-s;
        r.m[5]=c;
        return r;
    }
    static Mat4 rotationAroundAxis(Vec3 axisUnit, double angle){
        double x=axisUnit.x, y=axisUnit.y, z=axisUnit.z;
        double c=Math.cos(angle), s=Math.sin(angle), t=1-c;
        Mat4 r=new Mat4();
        r.m[0] = t*x*x + c;     r.m[4] = t*x*y - s*z;  r.m[8]  = t*x*z + s*y;  r.m[12]=0;
        r.m[1] = t*x*y + s*z;   r.m[5] = t*y*y + c;    r.m[9]  = t*y*z - s*x;  r.m[13]=0;
        r.m[2] = t*x*z - s*y;   r.m[6] = t*y*z + s*x;  r.m[10] = t*z*z + c;    r.m[14]=0;
        r.m[3]=r.m[7]=r.m[11]=0; r.m[15]=1;
        return r;
    }
    static Mat4 perspective(double fovYdeg, double aspect, double zNear, double zFar){
        double f = 1.0/Math.tan(Math.toRadians(fovYdeg)/2.0);
        Mat4 r=new Mat4(); Arrays.fill(r.m,0);
        r.m[0]=f/aspect; r.m[5]=f; r.m[10]=(zFar+zNear)/(zNear-zFar); r.m[11]=-1; r.m[14]=(2*zFar*zNear)/(zNear-zFar);
        return r;
    }
    static Mat4 lookAt(Vec3 eye, Vec3 center, Vec3 up){
        Vec3 f = center.sub(eye).normalized();
        Vec3 s = f.cross(up).normalized();
        Vec3 u = s.cross(f);
        Mat4 r = new Mat4();
        r.m[0]=s.x; r.m[4]=s.y; r.m[8] =s.z; r.m[12]= -s.dot(eye);
        r.m[1]=u.x; r.m[5]=u.y; r.m[9] =u.z; r.m[13]= -u.dot(eye);
        r.m[2]=-f.x; r.m[6]=-f.y; r.m[10]=-f.z; r.m[14]=  f.dot(eye);
        r.m[3]=0; r.m[7]=0; r.m[11]=0; r.m[15]=1;
        return r;
    }
    Mat4 mul(Mat4 o){
        Mat4 r = new Mat4(); Arrays.fill(r.m,0);
        for (int c = 0; c < 4 ;c++)
            for (int r0 = 0; r0 < 4; r0++)
                for(int k = 0; k < 4; k++)
                    r.m[c*4+r0]+= this.m[k*4+r0]*o.m[c*4+k];
        return r;
    }
    double[] mulVec4(double x,double y,double z,double w){
        return new double[]{
                m[0]*x + m[4]*y + m[8]*z  + m[12]*w,
                m[1]*x + m[5]*y + m[9]*z  + m[13]*w,
                m[2]*x + m[6]*y + m[10]*z + m[14]*w,
                m[3]*x + m[7]*y + m[11]*z + m[15]*w
        };
    }
}