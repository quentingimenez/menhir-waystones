/*
  This file is licensed under the MIT License!
  https://github.com/sylvxa/sswaystones/blob/main/LICENSE
*/
package lol.sylvie.sswaystones.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.io.IOException;
import java.nio.file.Path;
import lol.sylvie.sswaystones.storage.WaystoneFile;
import lol.sylvie.sswaystones.storage.WaystoneStorage;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.SavedDataStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SavedDataStorage.class)
public abstract class SavedDataStorageMixin {
    @WrapOperation(method = "tryWrite", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/NbtIo;writeCompressed(Lnet/minecraft/nbt/CompoundTag;Ljava/nio/file/Path;)V"))
    private void sswaystones$writeSafely(CompoundTag tag, Path file, Operation<Void> original,
            @Local(argsOnly = true) SavedDataType<?> type) throws IOException {
        if (type == WaystoneStorage.TYPE)
            WaystoneFile.write(tag, file);
        else
            original.call(tag, file);
    }
}
