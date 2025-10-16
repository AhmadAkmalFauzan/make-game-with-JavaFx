package com.example.demo1;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class game extends Application {

    // Game constants
    private static final int WIDTH = 800;
    private static final int HEIGHT = 600;
    private static final int PLAYER_SIZE = 60;
    private static final int ENEMY_SIZE = 50;
    private static final int BULLET_SIZE = 10;
    private static final int STAR_COUNT = 100;

    // Game objects
    private Player player;
    private List<Enemy> enemies;
    private List<Bullet> bullets;
    private List<Star> stars;
    private List<Explosion> explosions;

    // Game state
    private boolean gameRunning = true;
    private int score = 0;
    private int lives = 5;
    private int level = 1;

    // Graphics
    private Canvas canvas;
    private GraphicsContext gc;
    private Random random = new Random();

    // Images (in a real game, you would load these from files)
    // For simplicity, we'll use colored rectangles

    // Input handling
    private boolean upPressed, downPressed, leftPressed, rightPressed, spacePressed;
    private long lastBulletTime;
    private long lastEnemySpawnTime;

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage primaryStage) {
        Pane root = new Pane();
        canvas = new Canvas(WIDTH, HEIGHT);
        gc = canvas.getGraphicsContext2D();
        root.getChildren().add(canvas);

        Scene scene = new Scene(root, WIDTH, HEIGHT);
        setupInputHandling(scene);

        primaryStage.setTitle("Galaxy Defender - Space Shooter");
        primaryStage.setScene(scene);
        primaryStage.setResizable(false);
        primaryStage.show();

        initializeGame();
        startGameLoop();
    }

    private void initializeGame() {
        player = new Player(WIDTH / 2 - PLAYER_SIZE / 2, HEIGHT - PLAYER_SIZE - 20);
        enemies = new ArrayList<>();
        bullets = new ArrayList<>();
        stars = new ArrayList<>();
        explosions = new ArrayList<>();

        // Create background stars
        for (int i = 0; i < STAR_COUNT; i++) {
            stars.add(new Star(random.nextInt(WIDTH), random.nextInt(HEIGHT),
                    random.nextDouble() * 2 + 1));
        }

        // Create initial enemies
        spawnEnemies(5);
    }

    private void setupInputHandling(Scene scene) {
        scene.setOnKeyPressed(e -> {
            KeyCode code = e.getCode();
            if (code == KeyCode.UP || code == KeyCode.W) upPressed = true;
            if (code == KeyCode.DOWN || code == KeyCode.S) downPressed = true;
            if (code == KeyCode.LEFT || code == KeyCode.A) leftPressed = true;
            if (code == KeyCode.RIGHT || code == KeyCode.D) rightPressed = true;
            if (code == KeyCode.SPACE) spacePressed = true;
            if (code == KeyCode.R && !gameRunning) {
                // Restart game
                initializeGame();
                gameRunning = true;
                score = 0;
                lives = 5;
                level = 1;
            }
        });

        scene.setOnKeyReleased(e -> {
            KeyCode code = e.getCode();
            if (code == KeyCode.UP || code == KeyCode.W) upPressed = false;
            if (code == KeyCode.DOWN || code == KeyCode.S) downPressed = false;
            if (code == KeyCode.LEFT || code == KeyCode.A) leftPressed = false;
            if (code == KeyCode.RIGHT || code == KeyCode.D) rightPressed = false;
            if (code == KeyCode.SPACE) spacePressed = false;
        });
    }

    private void startGameLoop() {
        new AnimationTimer() {
            private long lastBulletTime = 0;
            private long lastEnemySpawnTime = 0;

            @Override
            public void handle(long now) {
                if (gameRunning) {
                    update(now);
                    render();
                } else {
                    renderGameOver();
                }
            }
        }.start();
    }

    private void update(long now) {
        // Update player position based on input
        if (upPressed && player.getY() > 0) player.move(0, -5);
        if (downPressed && player.getY() < HEIGHT - PLAYER_SIZE) player.move(0, 5);
        if (leftPressed && player.getX() > 0) player.move(-5, 0);
        if (rightPressed && player.getX() < WIDTH - PLAYER_SIZE) player.move(5, 0);

        // Handle shooting
        if (spacePressed && now - lastBulletTime > 200_000_000) { // 200ms cooldown
            bullets.add(new Bullet(player.getX() + PLAYER_SIZE / 2 - BULLET_SIZE / 2,
                    player.getY(), false));
            lastBulletTime = now;
        }

        // Spawn new enemies periodically
        if (now - lastEnemySpawnTime > 1_000_000_000) { // 1 second
            spawnEnemies(1);
            lastEnemySpawnTime = now;
        }

        // Update bullets
        Iterator<Bullet> bulletIterator = bullets.iterator();
        while (bulletIterator.hasNext()) {
            Bullet bullet = bulletIterator.next();
            bullet.update();

            // Remove bullets that are off screen
            if (bullet.getY() < 0 || bullet.getY() > HEIGHT) {
                bulletIterator.remove();
            }
        }

        // Update enemies
        Iterator<Enemy> enemyIterator = enemies.iterator();
        while (enemyIterator.hasNext()) {
            Enemy enemy = enemyIterator.next();
            enemy.update();

            // Remove enemies that are off screen
            if (enemy.getY() > HEIGHT) {
                enemyIterator.remove();
            }

            // Check collision with player
            if (collides(player, enemy)) {
                explosions.add(new Explosion(enemy.getX(), enemy.getY()));
                enemyIterator.remove();
                lives--;
                if (lives <= 0) {
                    gameRunning = false;
                }
            }

            // Check collision with bullets
            Iterator<Bullet> bulletIter = bullets.iterator();
            while (bulletIter.hasNext()) {
                Bullet bullet = bulletIter.next();
                if (!bullet.isEnemy() && collides(bullet, enemy)) {
                    explosions.add(new Explosion(enemy.getX(), enemy.getY()));
                    enemyIterator.remove();
                    bulletIter.remove();
                    score += 10;

                    // Check for level progression
                    if (score >= level * 100 ) {
                        level++;
                        spawnEnemies(level * 2);
                    }
                    break;
                }
            }
        }

        // Update explosions
        Iterator<Explosion> explosionIterator = explosions.iterator();
        while (explosionIterator.hasNext()) {
            Explosion explosion = explosionIterator.next();
            if (explosion.isFinished()) {
                explosionIterator.remove();
            } else {
                explosion.update();
            }
        }

        // Update stars (background)
        for (Star star : stars) {
            star.update();
            if (star.getY() > HEIGHT) {
                star.setY(0);
                star.setX(random.nextInt(WIDTH));
            }
        }
    }

    private void render() {
        // Clear canvas
        gc.setFill(Color.BLACK);
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        // Draw stars
        for (Star star : stars) {
            gc.setFill(Color.WHITE);
            gc.fillOval(star.getX(), star.getY(), star.getSize(), star.getSize());
        }

        // Draw player
        drawPlayer();

        // Draw enemies
        for (Enemy enemy : enemies) {
            drawEnemy(enemy);
        }

        // Draw bullets
        for (Bullet bullet : bullets) {
            drawBullet(bullet);
        }

        // Draw explosions
        for (Explosion explosion : explosions) {
            drawExplosion(explosion);
        }

        // Draw UI
        drawUI();
    }

    private void drawPlayer() {
        // Draw player ship with a cool design
        double x = player.getX();
        double y = player.getY();

        // Main body
        gc.setFill(Color.DARKBLUE);
        gc.fillRect(x + 10, y, PLAYER_SIZE - 20, PLAYER_SIZE);

        // Cockpit
        gc.setFill(Color.CYAN);
        gc.fillRect(x + 20, y + 10, PLAYER_SIZE - 40, PLAYER_SIZE - 30);

        // Wings
        gc.setFill(Color.ROYALBLUE);
        gc.fillRect(x, y + 15, 10, PLAYER_SIZE - 30);
        gc.fillRect(x + PLAYER_SIZE - 10, y + 15, 10, PLAYER_SIZE - 30);

        // Engine glow
        gc.setFill(Color.YELLOW);
        gc.fillRect(x + 25, y + PLAYER_SIZE - 5, PLAYER_SIZE - 50, 10);
        gc.setFill(Color.ORANGE);
        gc.fillRect(x + 30, y + PLAYER_SIZE, PLAYER_SIZE - 60, 5);
    }

    private void drawEnemy(Enemy enemy) {
        double x = enemy.getX();
        double y = enemy.getY();

        // Enemy ship with menacing design
        gc.setFill(Color.DARKRED);
        gc.fillRect(x, y, ENEMY_SIZE, ENEMY_SIZE);

        // Details
        gc.setFill(Color.RED);
        gc.fillRect(x + 5, y + 5, ENEMY_SIZE - 10, ENEMY_SIZE - 10);

        // "Eyes"
        gc.setFill(Color.YELLOW);
        gc.fillOval(x + 10, y + 15, 8, 8);
        gc.fillOval(x + ENEMY_SIZE - 18, y + 15, 8, 8);

        // Spikes
        gc.setFill(Color.ORANGE);
        for (int i = 0; i < 5; i++) {
            double spikeX = x + i * (ENEMY_SIZE / 4);
            gc.fillPolygon(
                    new double[]{spikeX, spikeX + 5, spikeX + 10},
                    new double[]{y, y - 8, y},
                    3
            );
        }
    }

    private void drawBullet(Bullet bullet) {
        double x = bullet.getX();
        double y = bullet.getY();

        if (bullet.isEnemy()) {
            // Enemy bullet (red)
            gc.setFill(Color.RED);
            gc.fillRect(x, y, BULLET_SIZE, BULLET_SIZE * 2);
            gc.setFill(Color.ORANGE);
            gc.fillRect(x + 2, y + 2, BULLET_SIZE - 4, BULLET_SIZE * 2 - 4);
        } else {
            // Player bullet (blue)
            gc.setFill(Color.CYAN);
            gc.fillRect(x, y, BULLET_SIZE, BULLET_SIZE * 2);
            gc.setFill(Color.BLUE);
            gc.fillRect(x + 2, y + 2, BULLET_SIZE - 4, BULLET_SIZE * 2 - 4);
        }
    }

    private void drawExplosion(Explosion explosion) {
        double x = explosion.getX();
        double y = explosion.getY();
        int radius = explosion.getRadius();

        // Explosion effect with multiple circles
        gc.setFill(Color.YELLOW);
        gc.fillOval(x - radius, y - radius, radius * 2, radius * 2);

        gc.setFill(Color.ORANGE);
        gc.fillOval(x - radius + 5, y - radius + 5, radius * 2 - 10, radius * 2 - 10);

        gc.setFill(Color.RED);
        gc.fillOval(x - radius + 10, y - radius + 10, radius * 2 - 20, radius * 2 - 20);
    }

    private void drawUI() {
        // Score
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", 20));
        gc.fillText("Score: " + score, 20, 30);

        // Lives
        gc.fillText("Lives: " + lives, 20, 60);

        // Level
        gc.fillText("Level: " + level, WIDTH - 100, 30);

        // Draw lives as ships
        for (int i = 0; i < lives; i++) {
            double x = 120 + i * 25;
            double y = 45;

            gc.setFill(Color.DARKBLUE);
            gc.fillRect(x, y, 15, 20);

            gc.setFill(Color.CYAN);
            gc.fillRect(x + 3, y + 5, 9, 10);
        }
    }

    private void renderGameOver() {
        // Semi-transparent overlay
        gc.setFill(Color.rgb(0, 0, 0, 0.7));
        gc.fillRect(0, 0, WIDTH, HEIGHT);

        // Game over text
        gc.setFill(Color.RED);
        gc.setFont(Font.font("Arial", 50));
        gc.fillText("GAME OVER", WIDTH / 2 - 150, HEIGHT / 2 - 50);

        // Final score
        gc.setFill(Color.WHITE);
        gc.setFont(Font.font("Arial", 30));
        gc.fillText("Final Score: " + score, WIDTH / 2 - 120, HEIGHT / 2);

        // Restart instruction
        gc.setFill(Color.YELLOW);
        gc.setFont(Font.font("Arial", 20));
        gc.fillText("Press R to Restart", WIDTH / 2 - 100, HEIGHT / 2 + 50);
    }

    private void spawnEnemies(int count) {
        for (int i = 0; i < count; i++) {
            double x = random.nextInt(WIDTH - ENEMY_SIZE);
            double y = -ENEMY_SIZE - random.nextInt(80);
            enemies.add(new Enemy(x, y));
        }
    }

    private boolean collides(GameObject obj1, GameObject obj2) {
        return obj1.getX() < obj2.getX() + obj2.getWidth() &&
                obj1.getX() + obj1.getWidth() > obj2.getX() &&
                obj1.getY() < obj2.getY() + obj2.getHeight() &&
                obj1.getY() + obj1.getHeight() > obj2.getY();
    }

    // Inner classes for game objects
    class Player extends GameObject {
        public Player(double x, double y) {
            super(x, y, PLAYER_SIZE, PLAYER_SIZE);
        }
    }

    class Enemy extends GameObject {
        private double speed = 1 + (level * 0.5);

        public Enemy(double x, double y) {
            super(x, y, ENEMY_SIZE, ENEMY_SIZE);
        }

        public void update() {
            move(0, speed);

            // Randomly shoot
            if (random.nextInt(300) == 0) {
                bullets.add(new Bullet(getX() + ENEMY_SIZE / 2 - BULLET_SIZE / 2,
                        getY() + ENEMY_SIZE, true));
            }
        }
    }

    class Bullet extends GameObject {
        private boolean isEnemy;
        private double speed;

        public Bullet(double x, double y, boolean isEnemy) {
            super(x, y, BULLET_SIZE, BULLET_SIZE * 2);
            this.isEnemy = isEnemy;
            this.speed = isEnemy ? 5 : -7;
        }

        public void update() {
            move(0, speed);
        }

        public boolean isEnemy() {
            return isEnemy;
        }
    }

    class Star extends GameObject {
        private double speed;

        public Star(double x, double y, double speed) {
            super(x, y, speed, speed);
            this.speed = speed;
        }

        public void update() {
            move(0, speed);
        }

        public double getSize() {
            return speed;
        }
    }

    class Explosion extends GameObject {
        private int radius = 5;
        private int maxRadius = 30;
        private boolean finished = false;

        public Explosion(double x, double y) {
            super(x, y, 0, 0);
        }

        public void update() {
            radius += 2;
            if (radius >= maxRadius) {
                finished = true;
            }
        }

        public int getRadius() {
            return radius;
        }

        public boolean isFinished() {
            return finished;
        }
    }

    abstract class GameObject {
        private double x, y;
        private double width, height;

        public GameObject(double x, double y, double width, double height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }

        public double getX() { return x; }
        public double getY() { return y; }
        public double getWidth() { return width; }
        public double getHeight() { return height; }

        public void setX(double x) { this.x = x; }
        public void setY(double y) { this.y = y; }

        public void move(double dx, double dy) {
            x += dx;
            y += dy;
        }
        
    }
}