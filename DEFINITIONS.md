# Arc definitions on Minecraft 26.4

The common API uses Minecraft types, Gson and Mojang codecs. It can run on a dedicated server. Register the same type IDs on both ends when sending Arc packets.

## Reading, editing and saving

Use a resource ID supplied by the enclosing file, quest or objective. Pass registry-aware ops for templates, effects and enchantments.

```java
var ops = player.level().registryAccess().createSerializationContext(JsonOps.INSTANCE);
var id = Identifier.parse("example:mine_stone");
Codec<IAction> codec = ArcCodecs.inline(id, owner);
IAction action = codec.parse(ops, json).getOrThrow();
JsonElement saved = codec.encodeStart(ops, action).getOrThrow();
```

Here `owner` is an `IActionHolder`. The inline reader binds it even if the source declares a different holder. The source object stays unchanged. Encoding produces a standalone action with an explicit holder. For standalone files use `ArcCodecs.action(id)`. The other entry points are `ArcCodecs.condition(id)`, `ArcCodecs.reward(id)` and `ArcCodecs.NUMBER_PROVIDER`. Check the returned `DataResult` before saving user input.

```json
{
  "type": "arc:on_break_block",
  "conditions": [
    {"type": "arc:block", "block": "minecraft:stone"},
    {"type": "arc:and", "conditions": [
      {"type": "arc:has_advancement", "id": "minecraft:story/root"},
      {"type": "arc:biome", "biomes": ["#minecraft:is_overworld"]},
      {"type": "arc:in_area", "x": 0, "y": 64, "z": 0, "radius": 32}
    ]}
  ],
  "rewards": [
    {"type": "arc:item", "item": "minecraft:emerald", "amount": {"type": "arc:constant", "value": 1}}
  ]
}
```

The existing serializers read the legacy JSON and retain their packet layouts. The codecs encode the current values, including objects constructed in Java or received over the network. They normalize shorthand, defaults, tag ordering and the legacy `arc:exp_level` alias. Preserve the original document separately when comments, unknown fields or formatting matter.

## Forms, schema and documentation

After type registration, iterate `ArcCodecs.definitions(resourceId)`. Use the pair `kind()` and `id()` as the key. Check `supportsEncoding()` before enabling edits. Each `ArcDefinition` supplies its codec, title and description translation keys, and ordered fields. The discriminator is the definition ID. Add it as `type` when constructing a JSON object.

- `ArcField.name()` is the JSON key. Resolve `labelKey()` and `descriptionKey()` on the client. Translation templates for existing descriptions may take arguments.
- `type()` describes one element and `list()` indicates an array. Recurse into `children()` for records and the object forms of item, block, effect and enchantment templates. For a block with no properties the canonical encoding is a string. For condition, reward and number-provider fields, select another definition of that kind. A number literal also works as a constant provider.
- `required()`, `defaultValue()` and `defaultFrom()` distinguish mandatory, literal and context-dependent fields. Null means unspecified. A derived default is a description, never executable code.
- `min()` and `max()` are inclusive editing hints. `choices()` contains serialized enum values, including comparison symbols. Use `registry()` and `tags()` to select pickers. Always validate the complete object through its codec. In particular, inventory alternatives and area shapes have cross-field constraints.

## Adding a type

Keep using `IActionType.register`, `IConditionType.register`, `IRewardType.register` or `INumberProviderType.register` during initialization. Implement `define` on your serializer, even if the body is empty because you have no custom fields. Third-party readers that omit it still load and sync, but encoding returns an error to avoid silently losing properties. The base fields (holder, conditions, rewards, inverted, chance and priority as applicable) are supplied automatically. Existing serializers can keep their packet methods. New conditions and rewards may implement `FieldSerializer.Condition<T>` or `FieldSerializer.Reward<T>` to share field encoding with the packet payload.

```java
public final class MinimumLevel extends AbstractCondition {
    public static final IConditionType<MinimumLevel> TYPE =
            IConditionType.register(Identifier.parse("example:minimum_level"), new Serializer());
    private final int level;

    public MinimumLevel(boolean inverted, int level) {
        super(inverted);
        this.level = level;
    }

    @Override public IConditionType<?> getType() { return TYPE; }
    @Override public boolean isMet(ActionData data) {
        return data.getPlayer().arc$getPlayer().experienceLevel >= level;
    }

    public static final class Serializer implements FieldSerializer.Condition<MinimumLevel> {
        @Override public void define(ArcFields<MinimumLevel> fields) {
            fields.field("level", ArcField.Type.INTEGER, c -> c.level)
                    .range(0, 100).optional(1)
                    .keys("example.level", "example.level.description");
        }

        @Override public MinimumLevel fromJson(Identifier id, JsonObject json, boolean inverted) {
            int level = GsonHelper.getAsInt(json, "level", 1);
            if (level < 0 || level > 100) throw new JsonParseException("Expected 0 to 100");
            return new MinimumLevel(inverted, level);
        }
    }
}
```

Initialize the class during mod setup. For an existing type you can register a presentation function with `ConditionDescription.register(type, condition -> new ConditionDescription(name, text, icon))`. The icon should be a fresh stack. Consumers call `condition.describe()` for a single icon and text, or `condition.getIcons(registries)` for the item and block alternatives, including tag members. Rebuild expanded lists after a tag reload. See the working reward example in [ChangeProbe](testmod-common/src/main/java/com/daqem/arc/test/ChangeProbe.java).

## Preview and dispatch

```java
var playerOnly = ConditionEvaluator.evaluate((ArcPlayer) player, action.getConditions());
var context = new ActionDataBuilder((ArcPlayer) player, action.getType())
        .withData(IActionDataType.BLOCK_STATE, state)
        .withData(IActionDataType.BLOCK_POSITION, pos).build();
context.setSourceActionHolder(owner);
var result = ConditionEvaluator.evaluate(context, action.getConditions());
for (var check : result.checks()) {
    if (!check.passed()) player.sendSystemMessage(check.explanation());
}
```

Preview inspects all branches, including `children()` of AND and OR. Missing event data and exceptions have separate statuses. Inversion only swaps PASS and FAIL. A decisive branch can determine a group even when another branch lacks data. The helper does not run rewards. Random checks sample a separate generator and distance checks leave accumulated progress intact. Custom conditions should be read-only and use `data.isPreview()` to suppress side effects. Operators can run `/arc explain <action>` as a player to check holder membership and conditions against current state.

Call `owner.addAction(action)` for a player-specific subscription, then attach the holder through `arc$addActionHolder`. For globally registered holders, `ActionHolderManager.getInstance().registerDynamic(action)` adds or replaces an action by ID across resource reloads. `removeDynamic(id)` restores any shadowed pack action. Register holders through `registerActionHolders` and remove them with `unregisterHolder`. Use the game thread. Refresh any custom client displays through your normal sync path.

```java
AutoCloseable route = ActionIndex.route(player -> List.of(teamFor(player), serverHolder));
// After changing this player's team
((ArcPlayer) player).arc$actionIndex().invalidate();
// When unloading the integration
route.close();
```

A route contributes holders in order after the player's own holders. Each holder type and ID runs once. Rewards use the triggering player. Only the matching action bucket is traversed, with stable descending reward priority. Changes during dispatch take effect on the next event. `AbstractActionHolder` invalidates subscribers through its mutation methods. Subclasses mutating the protected map directly must call `actionsChanged()`. Other holders can implement `watchActions` or use the uncached fallback.

## Player state and events

- `arc:has_advancement` reads completed progress by `id`. `arc:advancement` still checks the current event.
- `arc:stat` takes `stat_type` (default `minecraft:custom`), `stat` (for example `minecraft:jump`), `comparison` (default `>=`) and `value` (default 1).
- `arc:in_area` takes `x`, `y`, `z`, optional `dimension`, and either `radius` or all three of `end_x`, `end_y`, `end_z`. The sphere and box include their boundaries.
- `arc:item_in_inventory` accepts `item` or `items`, with item IDs, stack templates and `#namespace:tag` entries. Matching uses `check_components` and counts each non-equipment slot once. For the single-item legacy format, set `check_count` explicitly to compare a separate `count`. Lists and tags infer that check from a supplied count.
- `arc:remove_item` uses the same filter and an `amount` provider. `arc:remove_xp` takes `amount` and optional `levels` (default false for points). Both expose `tryRemove(data)` for all-or-nothing payment. A failed payment returns false. Ordinary reward lists continue executing, so use the return value before crediting a submission.

Knot's `PlayerChanges` supplies these server actions. All include `WORLD` and `BLOCK_POSITION`.

| Action | Additional IActionDataType keys |
|---|---|
| `arc:on_inventory_changed` | `CHANGED_SLOTS` (one batch per tick) |
| `arc:on_stat_changed` | `STAT`, `STAT_BEFORE`, `STAT_AFTER` |
| `arc:on_xp_changed` | `XP_BEFORE`, `XP_AFTER`, `XP_LEVEL`, `XP_TOTAL` |
| `arc:on_enter_biome` | `BIOME` |
| `arc:on_enter_structure` | `ENTERED_STRUCTURES` (new entries only) |

## Development builds and verification

This branch uses Java 25 and Minecraft 26.4. The development coordinate `com.daqem.knot:knot-{common,fabric,neoforge}:23.3.0-questlines.5f573c8` identifies Knot with the player change hooks. Released 23.3.0 lacks these classes. The loader metadata uses the base Knot version so that the development jars satisfy existing mods. Arc logs a warning and skips the five events if those hooks are absent at runtime.

For a fresh local build, use Knot revision `5f573c8` or compatible sources. To give its artifacts separate Maven Local coordinates while retaining the loader version, save the following as a local Gradle init script. Run it only with the Knot checkout and only for the three core publications.

```groovy
gradle.projectsEvaluated {
    [':common-core', ':fabric-core', ':neoforge-core'].each { path ->
        def core = gradle.rootProject.project(path)
        core.publishing.publications.maven.version = '23.3.0-questlines.5f573c8'
        core.tasks.withType(org.gradle.api.publish.tasks.GenerateModuleMetadata).configureEach {
            enabled = false
        }
    }
}
```

```sh
# In Knot
bash gradlew --max-workers=2 -I /path/to/your/local.init.gradle \
  :common-core:publishToMavenLocal :fabric-core:publishToMavenLocal :neoforge-core:publishToMavenLocal

# In ArcLib
bash gradlew --max-workers=2 build
export GRADLE_OPTS=-Dorg.gradle.workers.max=2
flock --close /tmp/questlines-26.4-mctest.lock mc-test run . --loaders fabric,neoforge
flock --close /tmp/questlines-26.4-mctest.lock mc-test run . --suite mc-test/compat
```

For another compatible build, override `-Pknot_version=...` and update both mc-test configurations. Local builds with the `-questlines.` suffix use a filtered Maven Local repository and pin transitive Knot dependencies. Downstream builds should likewise select that version for all Knot dependencies. Keep local builds separate from release publications.

The main game suite exercises registered definitions, packet parity, holder routing, preview isolation and player changes. Its lookup measurement checks that 100,000 calls reuse a single bucket with 2,000 unrelated actions. It measures lookup time only. The structure test feeds entry and exit snapshots to Knot's event invoker. The production suite runs with FallingTree and RightClickHarvest.
