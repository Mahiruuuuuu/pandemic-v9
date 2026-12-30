package com.pandemic;

public enum Kind {
	WALKER("walker", 24, 4, 0.28, 1.0),
	SPRINTER("sprinter", 20, 4, 0.35, 1.0),
	RUNT("runt", 10, 3, 0.4, 0.6),
	BRUTE("brute", 90, 10, 0.25, 1.8),
	IRONCLAD("ironclad", 40, 6, 0.26, 1.1),
	TOXIC("toxic", 26, 4, 0.29, 1.0),
	SCREAMER("screamer", 22, 3, 0.3, 1.05),
	BOMBER("bomber", 30, 2, 0.27, 1.15),
	FLESH("flesh", 120, 11, 0.25, 2.0),
	HEADLESS("headless", 26, 5, 0.34, 1.0),
	TENTACLE("tentacle", 44, 5, 0.27, 1.15),
	ONEARM("onearm", 20, 4, 0.28, 1.0),
	ONELEG("oneleg", 20, 4, 0.27, 1.0),
	CRAWLER("crawler", 16, 4, 0.27, 1.0);

	public final String id;
	public final double health, damage, speed, scale;

	Kind(String id, double health, double damage, double speed, double scale) {
		this.id = id;
		this.health = health;
		this.damage = damage;
		this.speed = speed;
		this.scale = scale;
	}
}
