package cc.snow.cosmetics.mixin;

import cc.snow.cosmetics.SnowStateAccess;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerEntityRenderState.class)
public abstract class PlayerEntityRenderStateMixin implements SnowStateAccess {
    @Unique
    private String snow$name;

    @Override
    public String snow$getName() {
        return snow$name;
    }

    @Override
    public void snow$setName(String name) {
        this.snow$name = name;
    }
}
