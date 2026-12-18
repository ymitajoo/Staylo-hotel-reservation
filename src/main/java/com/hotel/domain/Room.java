package com.hotel.domain;

/** A physical room. Instances are created through a RoomCreator (Factory Method). */
public class Room {

    private Long id;
    private int number;
    private RoomType type;

    public Room(Long id, int number, RoomType type) {
        this.id = id;
        this.number = number;
        this.type = type;
    }

    public Room(int number, RoomType type) {
        this(null, number, type);
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getNumber() { return number; }
    public void setNumber(int number) { this.number = number; }

    public RoomType getType() { return type; }
    public void setType(RoomType type) { this.type = type; }

    @Override
    public String toString() {
        return "Room{id=" + id + ", number=" + number + ", type=" + type.name()
                + ", price=" + type.basePrice() + ", capacity=" + type.capacity() + "}";
    }
}
