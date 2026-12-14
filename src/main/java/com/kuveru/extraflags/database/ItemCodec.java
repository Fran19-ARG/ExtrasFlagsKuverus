package com.kuveru.extraflags.database;
import org.bukkit.inventory.ItemStack;
import java.io.*;

public final class ItemCodec {
    private ItemCodec(){}
    public static byte[] encode(ItemStack item) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try(ObjectOutputStream out = new ObjectOutputStream(bytes)){ out.writeObject(item); }
        return bytes.toByteArray();
    }
    public static ItemStack decode(byte[] data) throws IOException, ClassNotFoundException {
        try(ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(data))){ return (ItemStack) in.readObject(); }
    }
}
