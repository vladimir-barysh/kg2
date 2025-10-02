import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.util.*;

public class Affine extends JFrame {
    public static void main(String[] args){ SwingUtilities.invokeLater(Affine::new); }

    // ---------- Рендер-панель ----------
    static class Canvas3D extends JPanel implements MouseListener, MouseMotionListener, MouseWheelListener {
        WireModel model = WireModel.letterB(1.5);
        Mat4 modelMatrix = Mat4.identity();

        // камера-орбита
        double camRadius = 6.0, camYaw = Math.toRadians(35), camPitch = Math.toRadians(20);
        final double camPitchMin = Math.toRadians(-89), camPitchMax = Math.toRadians(89);
        double fovY = 60, zNear = 0.1, zFar = 100;

        // ось вращения
        Vec3 axisP1 = new Vec3(0,0,0), axisP2 = new Vec3(1,1,0);
        boolean axisDefined = false;

        // анимация
        boolean spinning = false;
        double spinDegPerSec = 45.0;
        long lastTickNs = System.nanoTime();

        // мышь
        Point lastMouse = null;

        // таймер
        final javax.swing.Timer timer;

        // невидимые линии
        boolean hideInvisibleEdges = false;

        // Face fill buffers
        java.awt.image.BufferedImage colorBuf = new java.awt.image.BufferedImage(1,1,java.awt.image.BufferedImage.TYPE_INT_ARGB);
        double[][] zbufImg;
        boolean fillFaces = true; // color faces and use them for visibility
        // --- Hidden-line via simple z-buffer for edges ---

        Canvas3D(){
            setBackground(Color.white);
            addMouseListener(this);
            addMouseMotionListener(this);
            addMouseWheelListener(this);
            setFocusable(true);
            setFocusTraversalKeysEnabled(true);
            bindKeys();
            timer = new javax.swing.Timer(16, e -> {
                long now = System.nanoTime();
                double dt = (now - lastTickNs) * 1e-9;
                lastTickNs = now;
                if (spinning && axisDefined) {
                    double da = Math.toRadians(spinDegPerSec * dt);
                    rotateAroundLine(axisP1, axisP2, da);
                }
                repaint();
            });
            timer.start();
        }

        void setAxis(Vec3 p1, Vec3 p2){
            if (p1.sub(p2).len()==0) throw new IllegalArgumentException("Точки совпадают: ось нулевая.");
            axisP1 = p1; axisP2 = p2; axisDefined = true; repaint();
        }
        void clearAxis(){ axisDefined=false; spinning=false; repaint(); }
        void startPause(){ if(!axisDefined) return; spinning=!spinning; lastTickNs=System.nanoTime(); }
        void reverse(){ spinDegPerSec = -spinDegPerSec; }
        void setSpeedDegPerSec(double v){ spinDegPerSec = v; }
        void resetAll(){
            modelMatrix = Mat4.identity();
            camRadius = 6; camYaw = Math.toRadians(35); camPitch = Math.toRadians(20);
            fovY = 60; spinning=false; axisDefined=false; repaint();
        }
        void translate(double dx,double dy,double dz){ modelMatrix = Mat4.translation(dx,dy,dz).mul(modelMatrix); }
        void scaleUniform(double s){ modelMatrix = Mat4.scale(s,s,s).mul(modelMatrix); }
        void rotateX(double a){ modelMatrix = Mat4.rotationX(a).mul(modelMatrix); }
        void rotateY(double a){ modelMatrix = Mat4.rotationY(a).mul(modelMatrix); }
        void rotateZ(double a){ modelMatrix = Mat4.rotationZ(a).mul(modelMatrix); }
        void rotateAroundLine(Vec3 P1, Vec3 P2, double angle){
            Vec3 axis = P2.sub(P1); if(axis.len()==0) return;
            Mat4 T1 = Mat4.translation(-P1.x, -P1.y, -P1.z);
            Mat4 R  = Mat4.rotationAroundAxis(axis.normalized(), angle);
            Mat4 T2 = Mat4.translation(P1.x, P1.y, P1.z);
            modelMatrix = T2.mul(R).mul(T1).mul(modelMatrix);
        }

        @Override protected void paintComponent(Graphics g){
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D)g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int W=getWidth(), H=getHeight();

            double cx = camRadius * Math.cos(camPitch) * Math.cos(camYaw);
            double cy = camRadius * Math.sin(camPitch);
            double cz = camRadius * Math.cos(camPitch) * Math.sin(camYaw);
            Mat4 view = Mat4.lookAt(new Vec3(cx,cy,cz), new Vec3(0,0,0), new Vec3(0,1,0));
            Mat4 proj = Mat4.perspective(fovY, (double)W/H, zNear, zFar);
            Mat4 MVP  = proj.mul(view).mul(modelMatrix);

            // проекция вершин
            java.util.List<Point2D.Double> screen = new ArrayList<>(model.vertices.size());
            java.util.List<Double> zNDC = new ArrayList<>(model.vertices.size());
            for (Vec3 v : model.vertices){
                double[] r = MVP.mulVec4(v.x, v.y, v.z, 1.0);
                if (r[3]==0) continue;
                double x_ndc = r[0]/r[3], y_ndc = r[1]/r[3], z_ndc = r[2]/r[3];
                double sx=(x_ndc*0.5+0.5)*W, sy=(1.0-(y_ndc*0.5+0.5))*H;
                screen.add(new Point2D.Double(sx,sy));
                zNDC.add(z_ndc);
            }
            if (colorBuf.getWidth()!=W || colorBuf.getHeight()!=H){
                colorBuf = new java.awt.image.BufferedImage(W,H,java.awt.image.BufferedImage.TYPE_INT_ARGB);
                zbufImg = new double[W][H];
            }
            // Clear buffers
            java.awt.Graphics2D cg = colorBuf.createGraphics();
            cg.setComposite(java.awt.AlphaComposite.Src);
            cg.setColor(getBackground());
            cg.fillRect(0,0,W,H);
            cg.dispose();
            for(int x=0;x<W;x++) java.util.Arrays.fill(zbufImg[x], Double.POSITIVE_INFINITY);

            if (fillFaces && !model.faces.isEmpty()) {
                // Simple face color
                Color OUTER_COLOR = new Color(0, 196, 255); // наружная лента
                Color INNER_COLOR = new Color(0, 255, 0); // внутренняя лента
                Color FRONT_COLOR = new Color(255, 0, 0); // крышка перед
                Color BACK_COLOR  = new Color(255, 247, 0); // крышка зад
                // Rasterize each triangle
                for (int ti = 0; ti < model.faces.size(); ti++){
                    int[] tri = model.faces.get(ti);
                    WireModel.FaceGroup ga = model.faceGroups.get(ti);

                    Color faceCol = switch (ga) {
                        case OUTER_SIDE -> OUTER_COLOR;
                        case INNER_SIDE -> INNER_COLOR;
                        case FRONT_CAP  -> FRONT_COLOR;
                        case BACK_CAP   -> BACK_COLOR;
                    };
                    int argb = (0xFF<<24) | (faceCol.getRed()<<16) | (faceCol.getGreen()<<8) | faceCol.getBlue();

                    int ia=tri[0], ib=tri[1], ic=tri[2];
                    Point2D.Double A = screen.get(ia), B = screen.get(ib), C = screen.get(ic);
                    double za = zNDC.get(ia), zb = zNDC.get(ib), zc = zNDC.get(ic);
                    rasterTriZ(colorBuf, zbufImg, A,B,C, za,zb,zc, argb);
                }
                // Blit color buffer
                g2.drawImage(colorBuf, 0, 0, null);
            }
            // оси
            drawWorldAxes(g2, W, H, proj, view);

            // рёбра
            if(!hideInvisibleEdges && !fillFaces){
                g2.setStroke(new BasicStroke(2f));
                g2.setColor(new Color(30,30,30));
                for(int[] e : model.edges){
                    Point2D p1 = screen.get(e[0]);
                    Point2D p2 = screen.get(e[1]);
                    g2.draw(new Line2D.Double(p1, p2));
                }
            } else if (fillFaces){
                // Edge visibility against face z-buffer
                g2.setColor(new Color(30,30,30));
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for(int[] e : model.edges){
                    int ia=e[0], ib=e[1];
                    Point2D.Double A = (Point2D.Double)screen.get(ia);
                    Point2D.Double B = (Point2D.Double)screen.get(ib);
                    double za = zNDC.get(ia), zb = zNDC.get(ib);
                    double dx = B.x - A.x, dy = B.y - A.y;
                    int steps = (int)Math.max(Math.abs(dx), Math.abs(dy));
                    if (steps < 1) steps = 1;
                    boolean inSeg=false; double sx=0,sy=0, px=0,py=0;
                    for (int s=0; s<=steps; s++){
                        double t = s/(double)steps;
                        double fx = A.x + dx*t, fy = A.y + dy*t;
                        int x = (int)Math.round(fx), y=(int)Math.round(fy);
                        if (x<0||x>=W||y<0||y>=H) { inSeg=false; continue; }
                        double z = za*(1.0-t) + zb*t;
                        boolean vis = z <= zbufImg[x][y] + 1e-4; // small epsilon
                        if (vis){
                            if (!inSeg){ sx=fx; sy=fy; px=fx; py=fy; inSeg=true; }
                            else {
                                g2.draw(new java.awt.geom.Line2D.Double(px,py,fx,fy));
                                px=fx; py=fy;
                            }
                        } else inSeg=false;
                    }
                }
            } else {
                // Old line-only z-buffer mode
                int w=W, h=H;
                double[][] zbuf = new double[w][h];
                int[][] owner = new int[w][h];
                for (int x=0;x<w;x++){
                    java.util.Arrays.fill(zbuf[x], Double.POSITIVE_INFINITY);
                    java.util.Arrays.fill(owner[x], -1);
                }
                for(int ei=0; ei<model.edges.size(); ei++){
                    int[] e = model.edges.get(ei);
                    Point2D.Double A = (Point2D.Double)screen.get(e[0]);
                    Point2D.Double B = (Point2D.Double)screen.get(e[1]);
                    double zA = zNDC.get(e[0]);
                    double zB = zNDC.get(e[1]);
                    double dx = B.x - A.x, dy = B.y - A.y;
                    int steps = (int)Math.max(Math.abs(dx), Math.abs(dy));
                    if (steps < 1) steps = 1;
                    for (int s=0; s<=steps; s++){
                        double t = s/(double)steps;
                        int x = (int)Math.round(A.x + dx*t);
                        int y = (int)Math.round(A.y + dy*t);
                        if (x<0||x>=w||y<0||y>=h) continue;
                        double z = zA*(1.0-t) + zB*t;
                        if (z < zbuf[x][y]){ zbuf[x][y] = z; owner[x][y] = ei; }
                    }
                }
                g2.setColor(new Color(30,30,30));
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for(int ei=0; ei<model.edges.size(); ei++){
                    int[] e = model.edges.get(ei);
                    Point2D.Double A = (Point2D.Double)screen.get(e[0]);
                    Point2D.Double B = (Point2D.Double)screen.get(e[1]);
                    double dx = B.x - A.x, dy = B.y - A.y;
                    int steps = (int)Math.max(Math.abs(dx), Math.abs(dy));
                    if (steps < 1) steps = 1;
                    boolean inSeg=false; double sx=0,sy=0, px=0,py=0;
                    for (int s=0; s<=steps; s++){
                        double t = s/(double)steps;
                        int x = (int)Math.round(A.x + dx*t);
                        int y = (int)Math.round(A.y + dy*t);
                        if (x<0||x>=w||y<0||y>=h) { inSeg=false; continue; }
                        if (owner[x][y]==ei){
                            if (!inSeg){ inSeg=true; sx=x; sy=y; px=x; py=y; }
                            else { g2.draw(new java.awt.geom.Line2D.Double(px,py,x,y)); px=x; py=y; }
                        } else inSeg=false;
                    }
                }
            }
            // ось вращения
            if(axisDefined){
            Point2D.Double a1 = projectPoint(axisP1, proj.mul(view), W, H);
            Point2D.Double a2 = projectPoint(axisP2, proj.mul(view), W, H);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 10, new float[]{6,6}, 0));
            g2.setColor(new Color(0,120,255));
            g2.draw(new Line2D.Double(a1, a2));
            drawHandle(g2, a1, new Color(0,120,255));
            drawHandle(g2, a2, new Color(0,120,255));
            }

            // HUD: show hidden-line mode
            g2.setFont(g2.getFont().deriveFont(13f));
            String hud = "Hidden edges (V): " + (hideInvisibleEdges? "ON (z-buffered)" : "OFF");
            g2.setColor(new Color(255,255,255,180));
            g2.fillRoundRect(16, 16, 220, 26, 10, 10);
            g2.setColor(Color.DARK_GRAY);
            g2.drawRoundRect(16,16,220,26,10,10);
            g2.setColor(Color.BLACK);
            g2.drawString(hud, 26, 34);

            g2.dispose();
        }

        // Triangle raster with barycentric interpolation of z in NDC
        void rasterTriZ(java.awt.image.BufferedImage img, double[][] zbuf,
                        Point2D.Double A, Point2D.Double B, Point2D.Double C,
                        double za, double zb, double zc, int argb){
            int W = img.getWidth(), H = img.getHeight();
            int minX = (int)Math.max(0, Math.floor(Math.min(A.x, Math.min(B.x, C.x))));
            int maxX = (int)Math.min(W-1, Math.ceil (Math.max(A.x, Math.max(B.x, C.x))));
            int minY = (int)Math.max(0, Math.floor(Math.min(A.y, Math.min(B.y, C.y))));
            int maxY = (int)Math.min(H-1, Math.ceil (Math.max(A.y, Math.max(B.y, C.y))));
            double den = edge(B,C,A.x,A.y);
            if (Math.abs(den) < 1e-9) return;
            for (int y=minY; y<=maxY; y++) {
                for (int x=minX; x<=maxX; x++) {
                    double w1 = edge(B,C,x,y)/den;
                    double w2 = edge(C,A,x,y)/den;
                    double w3 = edge(A,B,x,y)/den;
                    if (w1>=-1e-6 && w2>=-1e-6 && w3>=-1e-6){
                        double z = w1*za + w2*zb + w3*zc; // smaller -> closer for typical OpenGL NDC
                        if (z < zbuf[x][y]){
                            zbuf[x][y] = z;
                            img.setRGB(x,y,argb);
                        }
                    }
                }
            }
        }
        static double edge(Point2D.Double a, Point2D.Double b, double px, double py){
            return (px - a.x)*(b.y - a.y) - (py - a.y)*(b.x - a.x);
        }

        private static void drawHandle(Graphics2D g2, Point2D.Double p, Color c){
            g2.setColor(Color.white); g2.fill(new Ellipse2D.Double(p.x-4,p.y-4,8,8));
            g2.setColor(c); g2.setStroke(new BasicStroke(1.5f)); g2.draw(new Ellipse2D.Double(p.x-4,p.y-4,8,8));
        }
        private static void drawWorldAxes(Graphics2D g2, int W, int H, Mat4 proj, Mat4 view){
            Mat4 VP = proj.mul(view);
            Vec3 O=new Vec3(0,0,0), X=new Vec3(2,0,0), Y=new Vec3(0,2,0), Z=new Vec3(0,0,2);
            Point2D.Double o=projectPoint(O, VP, W, H);
            Point2D.Double x=projectPoint(X, VP, W, H);
            Point2D.Double y=projectPoint(Y, VP, W, H);
            Point2D.Double z=projectPoint(Z, VP, W, H);
            Stroke old=g2.getStroke(); g2.setStroke(new BasicStroke(1.8f));
            g2.setColor(new Color(220,50,47)); g2.draw(new Line2D.Double(o,x)); g2.drawString("X",(int)x.x+4,(int)x.y);
            g2.setColor(new Color(133,153,0)); g2.draw(new Line2D.Double(o,y)); g2.drawString("Y",(int)y.x+4,(int)y.y);
            g2.setColor(new Color(38,139,210)); g2.draw(new Line2D.Double(o,z)); g2.drawString("Z",(int)z.x+4,(int)z.y);
            g2.setStroke(old);
        }
        private static Point2D.Double projectPoint(Vec3 v, Mat4 M, int W, int H){
            double[] r = M.mulVec4(v.x, v.y, v.z, 1.0);
            if(r[3]==0) r[3]=1e-9;
            r[0]/=r[3]; r[1]/=r[3];
            double sx=(r[0]*0.5+0.5)*W, sy=(1.0-(r[1]*0.5+0.5))*H;
            return new Point2D.Double(sx,sy);
        }
        private void bindKeys(){
            final double t = 0.1;
            final double s = 1.05;
            final double rotationAngle = Math.toRadians(5);

            InputMap im = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
            ActionMap am = getActionMap();

            // --- перемещение: W/S по X, A/D по Y, Q/E по Z ---
            im.put(KeyStroke.getKeyStroke("W"), "move+X");
            am.put("move+X", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(0, +t, 0); repaint(); }});

            im.put(KeyStroke.getKeyStroke("S"), "move-X");
            am.put("move-X", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(0, -t, 0); repaint(); }});

            im.put(KeyStroke.getKeyStroke("A"), "move-Y");
            am.put("move-Y", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(-t, 0, 0); repaint(); }});

            im.put(KeyStroke.getKeyStroke("D"), "move+Y");
            am.put("move+Y", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(+t, 0, 0); repaint(); }});

            im.put(KeyStroke.getKeyStroke("Q"), "move+Z");
            am.put("move+Z", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(0, 0, +t); repaint(); }});

            im.put(KeyStroke.getKeyStroke("E"), "move-Z");
            am.put("move-Z", new AbstractAction(){ public void actionPerformed(ActionEvent e){ translate(0, 0, -t); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0), "rotate+X");
            am.put("rotate+X", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateX(rotationAngle); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "rotate-X");
            am.put("rotate-X", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateX(-rotationAngle); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_RIGHT, 0), "rotate+Y");
            am.put("rotate+Y", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateY(rotationAngle); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, 0), "rotate-Y");
            am.put("rotate-Y", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateY(-rotationAngle); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_UP, 0), "rotate+Z");
            am.put("rotate+Z", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateZ(rotationAngle); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_PAGE_DOWN, 0), "rotate-Z");
            am.put("rotate-Z", new AbstractAction(){ public void actionPerformed(ActionEvent e){ rotateZ(-rotationAngle); repaint(); }});

            // --- масштаб ---
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, 0), "scale+");
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ADD, 0), "scale+");
            am.put("scale+", new AbstractAction(){ public void actionPerformed(ActionEvent e){ scaleUniform(s); repaint(); }});

            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, 0), "scale-");
            im.put(KeyStroke.getKeyStroke(KeyEvent.VK_SUBTRACT, 0), "scale-");
            am.put("scale-", new AbstractAction(){ public void actionPerformed(ActionEvent e){ scaleUniform(1.0/s); repaint(); }});

            im.put(KeyStroke.getKeyStroke("V"), "invis-edges");
            am.put("invis-edges", new AbstractAction(){ public void actionPerformed(ActionEvent e){ hideInvisibleEdges = !hideInvisibleEdges; repaint(); }});

        }
        @Override public void mousePressed(MouseEvent e){ lastMouse=e.getPoint(); requestFocusInWindow(); }
        @Override public void mouseReleased(MouseEvent e){ lastMouse=null; }
        @Override public void mouseDragged(MouseEvent e){
            if(lastMouse!=null){
                int dx=e.getX()-lastMouse.x, dy=e.getY()-lastMouse.y;
                double sens = 0.008;
                camYaw   -= dx*sens;
                camPitch -= dy*sens;
                camPitch = Math.max(camPitchMin, Math.min(camPitchMax, camPitch));
                lastMouse=e.getPoint(); repaint();
            }
        }
        @Override public void mouseWheelMoved(MouseWheelEvent e){
            if ((e.getModifiersEx() & InputEvent.CTRL_DOWN_MASK) != 0){
                camRadius = Math.max(1.0, Math.min(50.0, camRadius + e.getWheelRotation()*0.5));
            } else {
                fovY = Math.max(20, Math.min(100, fovY + e.getWheelRotation()*2));
            }
            repaint();
        }
        @Override public void mouseMoved(MouseEvent e){}
        @Override public void mouseClicked(MouseEvent e){}
        @Override public void mouseEntered(MouseEvent e){}
        @Override public void mouseExited(MouseEvent e){}
    }

    // ---------- Панель управления ----------
    static class ControlsPanel extends JPanel {
        final JTextField p1x = new JTextField(6), p1y = new JTextField(6), p1z = new JTextField(6);
        final JTextField p2x = new JTextField(6), p2y = new JTextField(6), p2z = new JTextField(6);
        final JButton btnApply = new JButton("Применить");
        final JButton btnClearAxis = new JButton("Сбросить ось");
        final JButton btnStartPause = new JButton("Старт / Пауза");
        final JButton btnReverse = new JButton("Противоположное направление");
        final JSlider speed = new JSlider(JSlider.HORIZONTAL, -180, 180, 45);
        final JButton btnResetAll = new JButton("Сбросить всё");

        ControlsPanel(Canvas3D canvas){
            setLayout(new GridBagLayout());
            setBorder(BorderFactory.createEmptyBorder(10,10,10,10));
            GridBagConstraints c = new GridBagConstraints();
            c.insets = new Insets(4,4,4,4);
            c.gridx=0; c.gridy=0; c.anchor=GridBagConstraints.WEST;

            JLabel title = new JLabel("<html><b>Введите точки оси вращения</b></html>");
            add(title, c);

            // P1
            c.gridy++; add(new JLabel("P1 (x y z):"), c);
            c.gridy++; add(row(p1x,p1y,p1z), c);

            // P2
            c.gridy++; add(new JLabel("P2 (x y z):"), c);
            c.gridy++; add(row(p2x,p2y,p2z), c);

            // Кнопки оси
            c.gridy++; add(btnApply, c);
            c.gridy++; add(btnClearAxis, c);

            // Скорость/управление анимацией
            c.gridy++; add(new JLabel("<html><b>Скорость анимации</b></html>"), c);
            c.gridy++; speed.setMajorTickSpacing(90); speed.setMinorTickSpacing(15);
            speed.setPaintTicks(true); speed.setPaintLabels(true);
            add(speed, c);
            c.gridy++; add(btnStartPause, c);
            c.gridy++; add(btnReverse, c);

            // Сброс
            c.gridy++; add(new JSeparator(), c);
            c.gridy++; add(btnResetAll, c);

            // Значения по умолчанию
            p1x.setText("0"); p1y.setText("0"); p1z.setText("0");
            p2x.setText("0"); p2y.setText("1"); p2z.setText("0");

            // Обработчики
            btnApply.addActionListener(e -> {
                try{
                    Vec3 p1 = parseVec3(p1x, p1y, p1z);
                    Vec3 p2 = parseVec3(p2x, p2y, p2z);
                    canvas.setAxis(p1, p2);
                }catch(Exception ex){
                    JOptionPane.showMessageDialog(this, "Ошибка: "+ex.getMessage(), "Ввод оси", JOptionPane.ERROR_MESSAGE);
                }
            });
            btnClearAxis.addActionListener(e -> canvas.clearAxis());
            btnStartPause.addActionListener(e -> canvas.startPause());
            btnReverse.addActionListener(e -> canvas.reverse());
            speed.addChangeListener(e -> canvas.setSpeedDegPerSec(speed.getValue()));
            btnResetAll.addActionListener(e -> canvas.resetAll());

            JLabel help = new JLabel(
                    "<html>" +
                            "<b>Управление:</b><br>" +
                            "W/S,A/D,Q/E — перемещение<br>" +
                            "+/- — масштаб<br>" +
                            "Стрелки/PgUp/PgUp - вращение вокруг осей<br>" +
                            "</html>"
            );
            help.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
            c.gridy++;
            c.fill = GridBagConstraints.HORIZONTAL;
            add(help, c);

        }

        private static JPanel row(JComponent... comps){
            JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4,0));
            for (JComponent jc: comps) { p.add(jc); }
            return p;
        }
        private static Vec3 parseVec3(JTextField x, JTextField y, JTextField z){
            return new Vec3(Double.parseDouble(x.getText().trim()),
                    Double.parseDouble(y.getText().trim()),
                    Double.parseDouble(z.getText().trim()));
        }
    }

    // ---------- Окно ----------
    private Affine(){
        super("2 лабораторная");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        Canvas3D canvas = new Canvas3D();
        ControlsPanel controls = new ControlsPanel(canvas);

        add(canvas, BorderLayout.CENTER);
        add(controls, BorderLayout.EAST);

        setSize(1100, 720);
        setLocationRelativeTo(null);
        setVisible(true);
    }
}