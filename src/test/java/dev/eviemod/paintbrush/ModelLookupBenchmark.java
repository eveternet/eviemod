package dev.eviemod.paintbrush;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Local CPU benchmark of the model override lookup used during item rendering. */
public final class ModelLookupBenchmark {
    public static void main(String[] args) throws Exception {
        dev.eviemod.compat.ItemFixtures.bootstrap();
        var original = Identifier.withDefaultNamespace("bow");
        var custom = Identifier.withDefaultNamespace("diamond_sword");
        var stacks = new ItemStack[54];
        var file = Files.createTempFile("eviemod-bench-", ".json");
        try {
            var models = new ModelOverrides(file);
            for (int i = 0; i < stacks.length; i++) {
                var uuid = new UUID(0, i);
                var tag = new CompoundTag();
                tag.putString("id", "JUJU_SHORTBOW");
                tag.putString("uuid", uuid.toString());
                var enchantments = new CompoundTag();
                enchantments.putInt("power", 6);
                enchantments.putInt("overload", 5);
                tag.put("enchantments", enchantments);
                stacks[i] = new ItemStack(Items.BOW);
                stacks[i].set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                if (i % 2 == 0) models.set(uuid, custom);
            }
            var samples = new double[7];
            int passes = 10_000;
            for (int sample = -4; sample < samples.length; sample++) {
                int hits = 0;
                long start = System.nanoTime();
                for (int pass = 0; pass < passes; pass++) {
                    for (var stack : stacks) {
                        if (models.resolve(stack, original).equals(custom)) hits++;
                    }
                }
                long elapsed = System.nanoTime() - start;
                if (hits != passes * stacks.length / 2) throw new AssertionError(hits);
                if (sample >= 0) samples[sample] = (double) elapsed / (passes * stacks.length);
            }
            Arrays.sort(samples);
            System.out.printf("Model lookup: median %.1f ns/item, range %.1f–%.1f%n",
                samples[3], samples[0], samples[6]);
        } finally {
            Files.deleteIfExists(file);
        }
    }
}
