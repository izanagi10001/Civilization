package view.map.improvement;

import java.awt.Color;
import java.awt.Graphics2D;

public interface ImprovementPainter {
    String label();

    Color groundTint();

    void paintGround(Graphics2D graphics, boolean exhausted);

    void paintStructure(Graphics2D graphics, boolean exhausted);
}
