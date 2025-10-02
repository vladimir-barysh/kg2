import javax.swing.*;
import java.util.ArrayList;
import java.util.List;

import static javax.swing.JComponent.WHEN_FOCUSED;

public class WireModel {
    enum FaceGroup { OUTER_SIDE, INNER_SIDE, FRONT_CAP, BACK_CAP }
    List<int[]> faces = new ArrayList<>();
    List<FaceGroup> faceGroups = new ArrayList<>();

    void addTri(int a, int b, int c, FaceGroup g) {
        faces.add(new int[]{a,b,c});
        faceGroups.add(g);
    }
    // Build side faces between back (0..11) and front (12..23) rings:
    void buildSideFaces() {
        int n = vertices.size()/2;           // 12
        int outerStart=0, outerCount=8;
        int innerStart=8, innerCount=4;

        // Внешняя боковая лента
        for (int i=0;i<outerCount;i++) {
            int i0 = outerStart + i;
            int i1 = outerStart + (i+1)%outerCount;
            int f0 = i0 + n, f1 = i1 + n;
            addTri(i0, i1, f1, FaceGroup.OUTER_SIDE);
            addTri(i0, f1, f0, FaceGroup.OUTER_SIDE);
        }
        // Внутренняя (вокруг отверстия)
        for (int i=0;i<innerCount;i++) {
            int i0 = innerStart + i;
            int i1 = innerStart + (i+1)%innerCount;
            int f0 = i0 + n, f1 = i1 + n;
            addTri(i0, f1, i1, FaceGroup.INNER_SIDE);
            addTri(i0, f0, f1, FaceGroup.INNER_SIDE);
        }

        addTri(0, 1, 4, FaceGroup.BACK_CAP);
        addTri(1, 2, 4, FaceGroup.BACK_CAP);
        addTri(2, 3, 4, FaceGroup.BACK_CAP);
        addTri(0, 4, 11, FaceGroup.BACK_CAP);
        addTri(5, 8, 9, FaceGroup.BACK_CAP);
        addTri(5, 6, 9, FaceGroup.BACK_CAP);
        addTri(6, 7, 9, FaceGroup.BACK_CAP);
        addTri(7, 9, 10, FaceGroup.BACK_CAP);
        addTri(7, 10, 11, FaceGroup.BACK_CAP);
        addTri(0, 7, 11, FaceGroup.BACK_CAP);

        addTri(12, 13, 16, FaceGroup.FRONT_CAP);
        addTri(13, 14, 16, FaceGroup.FRONT_CAP);
        addTri(14, 15, 16, FaceGroup.FRONT_CAP);
        addTri(12, 16, 23, FaceGroup.FRONT_CAP);
        addTri(17, 20, 21, FaceGroup.FRONT_CAP);
        addTri(17, 18, 21, FaceGroup.FRONT_CAP);
        addTri(18, 19, 21, FaceGroup.FRONT_CAP);
        addTri(19, 21, 22, FaceGroup.FRONT_CAP);
        addTri(19, 22, 23, FaceGroup.FRONT_CAP);
        addTri(12, 19, 23, FaceGroup.FRONT_CAP);

    }


    java.util.List<Vec3> vertices = new ArrayList<>();
    java.util.List<int[]> edges = new ArrayList<>();
    static WireModel letterB(double s) {
        WireModel m = new WireModel();
        double w = s, h = s*1.5, thirdW = w/3, fifthH = h/5;
        // Задняя буква
        m.vertices.add(new Vec3(0, 0, 0)); //0
        m.vertices.add(new Vec3(0, h, 0)); //1
        m.vertices.add(new Vec3(w, h, 0)); //2
        m.vertices.add(new Vec3(w, 4*fifthH, 0)); //3
        m.vertices.add(new Vec3(thirdW, 4*fifthH, 0)); //4
        m.vertices.add(new Vec3(thirdW, 3*fifthH, 0)); //5
        m.vertices.add(new Vec3(w, 3*fifthH, 0)); //6
        m.vertices.add(new Vec3(w, 0, 0)); //7
        // Заднее отверстие
        m.vertices.add(new Vec3(thirdW, 2*fifthH, 0)); //8
        m.vertices.add(new Vec3(2*thirdW, 2*fifthH, 0)); //9
        m.vertices.add(new Vec3(2*thirdW, fifthH, 0)); //10
        m.vertices.add(new Vec3(thirdW, fifthH, 0)); //11
        // Передняя буква (z=1)
        m.vertices.add(new Vec3(0, 0, 1)); //12
        m.vertices.add(new Vec3(0, h, 1)); //13
        m.vertices.add(new Vec3(w, h, 1)); //14
        m.vertices.add(new Vec3(w, 4*fifthH, 1)); //15
        m.vertices.add(new Vec3(thirdW, 4*fifthH, 1)); //16
        m.vertices.add(new Vec3(thirdW, 3*fifthH, 1)); //17
        m.vertices.add(new Vec3(w, 3*fifthH, 1)); //18
        m.vertices.add(new Vec3(w, 0, 1)); //19
        // Переднее отверстие
        m.vertices.add(new Vec3(thirdW, 2*fifthH, 1)); //20
        m.vertices.add(new Vec3(2*thirdW, 2*fifthH, 1)); //21
        m.vertices.add(new Vec3(2*thirdW, fifthH, 1)); //22
        m.vertices.add(new Vec3(thirdW, fifthH, 1)); //23
        // Рёбра: контуры
        for (int i=0;i<7;i++) m.edges.add(new int[]{i,i+1}); m.edges.add(new int[]{7,0});
        for (int i=8;i<11;i++) m.edges.add(new int[]{i,i+1}); m.edges.add(new int[]{11,8});
        for (int i=12;i<19;i++) m.edges.add(new int[]{i,i+1}); m.edges.add(new int[]{19,12});
        for (int i=20;i<23;i++) m.edges.add(new int[]{i,i+1}); m.edges.add(new int[]{23,20});
        // Соединение передней/задней
        for (int i=0;i<m.vertices.size()/2;i++) m.edges.add(new int[]{i,i+12});
        m.buildSideFaces();
        return m;
    }
    Vec3 centroid(){
        double sx=0,sy=0,sz=0; for(Vec3 v:vertices){ sx+=v.x; sy+=v.y; sz+=v.z; }
        int n=vertices.size(); return new Vec3(sx/n,sy/n,sz/n);
    }
}
