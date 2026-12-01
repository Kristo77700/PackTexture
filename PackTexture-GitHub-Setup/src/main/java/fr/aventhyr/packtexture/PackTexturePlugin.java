package fr.aventhyr.packtexture;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

public final class PackTexturePlugin extends JavaPlugin implements Listener {
    private NamespacedKey visualKey;
    private NamespacedKey managedKey;
    private NamespacedKey previousInvisibleKey;
    private NamespacedKey testMobIdKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        visualKey = new NamespacedKey(this, "visual");
        managedKey = new NamespacedKey(this, "managed");
        previousInvisibleKey = new NamespacedKey(this, "previous_invisible");
        testMobIdKey = new NamespacedKey("aventhyr", "mob_id");

        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("PackTexture demarre - detection automatique des mobs Aventhyr activee.");

        Bukkit.getScheduler().runTask(this, () -> {
            for (World world : Bukkit.getWorlds()) {
                for (Entity entity : world.getEntities()) {
                    applyIfCustomMob(entity);
                }
            }
        });
    }

    @Override
    public void onDisable() {
        for (World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                removeVisual(entity, true);
            }
        }
    }

    @EventHandler
    public void onMobSpawn(EntitySpawnEvent event) {
        Bukkit.getScheduler().runTask(this, () -> applyIfCustomMob(event.getEntity()));
    }

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Bukkit.getScheduler().runTask(this, () -> {
            for (Entity entity : event.getChunk().getEntities()) {
                applyIfCustomMob(entity);
            }
        });
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        removeVisual(event.getEntity(), false);
    }

    private void applyIfCustomMob(Entity entity) {
        if (!(entity instanceof LivingEntity living) || !entity.isValid()) return;

        String mobId = readMobId(entity);
        if (mobId == null || mobId.isBlank()) return;

        String model = getConfig().getString("mobs." + mobId + ".model");
        if (model == null || model.isBlank()) {
            if (getConfig().getBoolean("settings.log-unmapped-mobs", true)) {
                getLogger().fine("Aucun modele configure pour le mob Aventhyr: " + mobId);
            }
            return;
        }

        // Avoid duplicates when an entity is scanned at startup and again on chunk load.
        for (Entity passenger : entity.getPassengers()) {
            if (passenger instanceof ItemDisplay display
                    && display.getPersistentDataContainer().has(visualKey, PersistentDataType.BYTE)) {
                return;
            }
        }

        try {
            boolean hideVanilla = getConfig().getBoolean("settings.hide-vanilla-mob", true);
            PersistentDataContainer pdc = entity.getPersistentDataContainer();
            if (hideVanilla && !pdc.has(managedKey, PersistentDataType.BYTE)) {
                pdc.set(previousInvisibleKey, PersistentDataType.BYTE, (byte) (living.isInvisible() ? 1 : 0));
                pdc.set(managedKey, PersistentDataType.BYTE, (byte) 1);
                living.setInvisible(true);
            }

            Location location = entity.getLocation();
            ItemDisplay display = (ItemDisplay) entity.getWorld().spawnEntity(location, EntityType.ITEM_DISPLAY);
            ItemStack item = new ItemStack(Material.PAPER);
            item.setData(DataComponentTypes.ITEM_MODEL, Key.key("packtexture", "mobs/" + model));

            display.setItemStack(item);
            display.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
            display.setPersistent(false);
            display.setInvulnerable(true);
            display.setSilent(true);
            display.setGravity(false);
            display.setInterpolationDuration(2);
            display.getPersistentDataContainer().set(visualKey, PersistentDataType.BYTE, (byte) 1);

            double scale = getConfig().getDouble("mobs." + mobId + ".scale", 1.0);
            double offsetY = getConfig().getDouble("mobs." + mobId + ".offset-y", -1.0);
            display.setTransformation(new Transformation(
                    new Vector3f(0.0f, (float) offsetY, 0.0f),
                    new Quaternionf(),
                    new Vector3f((float) scale, (float) scale, (float) scale),
                    new Quaternionf()
            ));

            if (!entity.addPassenger(display)) {
                display.remove();
                restoreVanillaVisibility(entity);
                getLogger().warning("Impossible d'attacher le modele '" + model + "' au mob " + mobId);
            } else {
                getLogger().fine("Modele '" + model + "' applique au mob " + mobId);
            }
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Erreur lors de l'application du modele au mob " + mobId, exception);
        }
    }

    private String readMobId(Entity entity) {
        PersistentDataContainer pdc = entity.getPersistentDataContainer();

        // Preferred key: avẹnthyr:mob_id. We also scan all PDC keys to tolerate
        // small differences between Aventhyr builds without hard-coding its namespace.
        String direct = pdc.get(testMobIdKey, PersistentDataType.STRING);
        if (direct != null && !direct.isBlank()) return direct;

        for (NamespacedKey key : pdc.getKeys()) {
            if (!key.getKey().equalsIgnoreCase("mob_id")) continue;
            String value = pdc.get(key, PersistentDataType.STRING);
            if (value != null && !value.isBlank()) return value;
        }
        return null;
    }

    private void removeVisual(Entity entity, boolean restoreVisibility) {
        for (Entity passenger : new ArrayList<>(entity.getPassengers())) {
            if (passenger instanceof ItemDisplay display
                    && display.getPersistentDataContainer().has(visualKey, PersistentDataType.BYTE)) {
                display.remove();
            }
        }
        if (restoreVisibility) restoreVanillaVisibility(entity);
    }

    private void restoreVanillaVisibility(Entity entity) {
        if (!(entity instanceof LivingEntity living)) return;
        PersistentDataContainer pdc = entity.getPersistentDataContainer();
        if (!pdc.has(managedKey, PersistentDataType.BYTE)) return;
        byte wasInvisible = pdc.getOrDefault(previousInvisibleKey, PersistentDataType.BYTE, (byte) 0);
        living.setInvisible(wasInvisible == 1);
        pdc.remove(managedKey);
        pdc.remove(previousInvisibleKey);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!command.getName().equalsIgnoreCase("packtexture")) return false;

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage("§6PackTexture §7- commandes :");
            sender.sendMessage("§e/packtexture list §7- liste les identifiants configurés");
            sender.sendMessage("§e/packtexture reload §7- recharge la configuration");
            sender.sendMessage("§e/packtexture test <id> §7- fait apparaître un mob de test");
            return true;
        }

        if (args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage("§aConfiguration PackTexture rechargee.");
            return true;
        }

        if (args[0].equalsIgnoreCase("list")) {
            sender.sendMessage("§6Modeles PackTexture configures :");
            for (String id : getConfig().getConfigurationSection("mobs").getKeys(false)) {
                sender.sendMessage("§e- " + id + " §7-> §f" + getConfig().getString("mobs." + id + ".model"));
            }
            return true;
        }

        if (args[0].equalsIgnoreCase("test")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Cette commande doit etre executee en jeu.");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage("§cUsage : /packtexture test <identifiant>");
                return true;
            }
            String id = args[1].toLowerCase();
            if (!getConfig().contains("mobs." + id + ".model")) {
                sender.sendMessage("§cIdentifiant inconnu dans config.yml : " + id);
                return true;
            }
            Zombie test = (Zombie) player.getWorld().spawnEntity(player.getLocation(), EntityType.ZOMBIE);
            test.setAI(false);
            test.setSilent(true);
            test.setCustomName("§dPackTexture Test: " + id);
            test.setCustomNameVisible(true);
            test.getPersistentDataContainer().set(testMobIdKey, PersistentDataType.STRING, id);
            applyIfCustomMob(test);
            sender.sendMessage("§aMob de test cree : " + id + ". Utilise /kill @e[type=zombie,sort=nearest,limit=1] pour le supprimer.");
            return true;
        }

        sender.sendMessage("§cCommande inconnue. Utilise /packtexture help.");
        return true;
    }
}
