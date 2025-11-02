package com.gabriel.draw.controller;

import com.gabriel.draw.component.PropertySheet;
import com.gabriel.draw.model.*;
import com.gabriel.draw.model.Image;
import com.gabriel.draw.model.Rectangle;
import com.gabriel.draw.service.DrawingCommandAppService;
import com.gabriel.draw.view.DrawingStatusPanel;
import com.gabriel.drawfx.DrawMode;
import com.gabriel.drawfx.model.Drawing;
import com.gabriel.drawfx.util.Normalizer;
import com.gabriel.drawfx.SelectionMode;
import com.gabriel.drawfx.ShapeMode;
import com.gabriel.draw.view.DrawingView;
import com.gabriel.drawfx.service.AppService;
import com.gabriel.drawfx.model.Shape;
import lombok.Setter;

import java.util.List;
import java.awt.*;
import java.awt.event.*;

public class DrawingController implements MouseListener, MouseMotionListener, KeyListener {
    Point start;
    private Point end;
    private Point dragStart;

    private final AppService appService;
    private final Drawing drawing;

    @Setter
    private DrawingView drawingView;

    @Setter
    private DrawingStatusPanel drawingStatusPanel;

    @Setter
    private PropertySheet propertySheet;

    private Shape currentShape = null;
    private boolean hasDragged = false;

    public DrawingController(AppService appService, DrawingView drawingView) {
        this.appService = appService;
        this.drawing = appService.getDrawing();
        this.drawingView = drawingView;
        drawingView.addMouseListener(this);
        drawingView.addMouseMotionListener(this);
    }

    @Override
    public void mouseClicked(MouseEvent e) {

    }

    @Override
    public void mousePressed(MouseEvent e) {
        if (appService.getDrawMode() == DrawMode.Idle) {
            start = e.getPoint();
            dragStart = new Point(start);
            hasDragged = false;

            ShapeMode currentShapeMode = appService.getShapeMode();
            if (currentShapeMode == ShapeMode.Select) {
                appService.search(start, !e.isControlDown());
            } else {
                if (currentShape != null) {
                    currentShape.setSelected(false);
                }
                switch (currentShapeMode) {
                    case Line:
                        currentShape = new Line(start);
                        currentShape.setColor(appService.getColor());
                        currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, false);
                        break;
                    case Rectangle:
                        currentShape = new Rectangle(start);
                        currentShape.setColor(appService.getColor());
                        currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, false);
                        break;
                    case Text:
                        currentShape = new Text(start);
                        currentShape.setColor(appService.getColor());
                        currentShape.setText(drawing.getText());
                        currentShape.setFont(drawing.getFont());

                        Graphics g = drawingView.getGraphics();
                        if (g != null && drawing.getFont() != null && drawing.getText() != null) {
                            FontMetrics fm = g.getFontMetrics(drawing.getFont());
                            int textWidth = fm.stringWidth(drawing.getText());
                            int textHeight = fm.getHeight();
                            int textAscent = fm.getAscent();

                            currentShape.setLocation(new Point(start.x, start.y - textAscent));
                            currentShape.setWidth(textWidth);
                            currentShape.setHeight(textHeight);

                            end = new Point(start.x + textWidth, start.y + textHeight - textAscent);
                        } else {
                            currentShape.setWidth(100);
                            currentShape.setHeight(20);
                            end = new Point(start.x + 100, start.y + 20);
                        }
                        currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, true);
                        break;
                    case Ellipse:
                        currentShape = new Ellipse(start);
                        currentShape.setColor(appService.getColor());
                        currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, false);
                        break;
                    case Image:
                        currentShape = new Image(start);
                        currentShape.setImageFilename(drawing.getImageFilename());
                        currentShape.setColor(appService.getColor());
                        currentShape.setThickness(appService.getThickness());
                }
            }
            // FIX: Direct call, no command
            appService.setDrawMode(DrawMode.MousePressed);
        }
    }

    @Override
    public void mouseReleased(MouseEvent e) {
        if (appService.getShapeMode() != ShapeMode.Text || appService.getDrawMode() != DrawMode.MousePressed) {
            end = e.getPoint();
        }

        if (appService.getDrawMode() == DrawMode.MousePressed) {
            if (appService.getShapeMode() == ShapeMode.Select) {
                Shape selectedShape = drawing.getSelectedShape();

                // FIX: Only create command if actually dragged
                if (selectedShape != null && hasDragged) {
                    if (selectedShape.getSelectionMode() == SelectionMode.None) {
                        // ONE move command for entire drag
                        appService.move(selectedShape, dragStart, end);
                        drawingView.repaint();
                    } else {
                        // ONE scale command for entire drag
                        appService.scale(selectedShape, dragStart, end);
                        Normalizer.normalize(selectedShape);
                        drawingView.repaint();
                    }
                }
            } else {
                // Creating new shape
                currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, true);
                appService.scale(currentShape, end);
                currentShape.setText(drawing.getText());
                currentShape.setFont(drawing.getFont());
                currentShape.setGradient(drawing.isGradient());
                currentShape.setFill(drawing.getFill());
                currentShape.setStartColor(drawing.getStartColor());
                currentShape.setEndColor(drawing.getEndColor());
                Normalizer.normalize(currentShape);
                appService.create(currentShape);
                currentShape.setSelected(true);
                drawing.setSelectedShape(currentShape);
                drawing.setShapeMode(ShapeMode.Select);
                drawingView.repaint();
            }
            // FIX: Direct call, no command
            appService.setDrawMode(DrawMode.Idle);
            hasDragged = false;
        }
        propertySheet.populateTable(appService);
        drawingView.repaint();
    }

    @Override
    public void mouseEntered(MouseEvent e) {

    }

    @Override
    public void mouseExited(MouseEvent e) {

    }

    @Override
    public void mouseDragged(MouseEvent e) {
        if (appService.getDrawMode() == DrawMode.MousePressed) {
            hasDragged = true;
            Point currentEnd = e.getPoint();

            if (drawing.getShapeMode() == ShapeMode.Select) {
                Shape selectedShape = drawing.getSelectedShape();
                if (selectedShape != null) {
                    if (selectedShape.getSelectionMode() == SelectionMode.None) {
                        // Direct manipulation - no commands during drag
                        int dx = currentEnd.x - start.x;
                        int dy = currentEnd.y - start.y;

                        List<Shape> shapes = drawing.getShapes();
                        for (Shape shape : shapes) {
                            if (shape.isSelected()) {
                                shape.getRendererService().render(drawingView.getGraphics(), shape, true);
                                Point loc = shape.getLocation();
                                loc.x += dx;
                                loc.y += dy;
                                shape.getRendererService().render(drawingView.getGraphics(), shape, true);
                            }
                        }
                    } else {
                        // FIX: Use underlying service directly to avoid command creation
                        AppService underlyingService = ((DrawingCommandAppService) appService).getUnderlyingService();
                        underlyingService.scale(selectedShape, start, currentEnd);
                        drawingView.repaint();
                    }
                }
                start = currentEnd;
            } else {
                // Drawing new shape
                currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, true);
                // FIX: Use underlying service directly
                AppService underlyingService = ((DrawingCommandAppService) appService).getUnderlyingService();
                underlyingService.scale(currentShape, currentEnd);
                currentShape.getRendererService().render(drawingView.getGraphics(), currentShape, true);
            }
        }
    }

    @Override
    public void mouseMoved(MouseEvent e) {
        drawingStatusPanel.setPoint(e.getPoint());
    }

    @Override
    public void keyTyped(KeyEvent e) {

    }

    @Override
    public void keyPressed(KeyEvent e) {

    }

    @Override
    public void keyReleased(KeyEvent e) {

    }
}