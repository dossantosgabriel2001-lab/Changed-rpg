import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class MapLayoutSmokeTest {
        public static void main(String[] args) throws IOException {
                if (args.length == 1 && "enemy-profiles".equals(args[0])) {
                        enemyProfilesRoundTrip();
                        System.out.println("Enemy profile smoke test passed.");
                        return;
                }
                if (args.length == 1 && "round-trips".equals(args[0])) {
                        enemyProfilesRoundTrip();
                        roundTripsCurrentMaps();
                        roundTripsLootTablesAndLootButtons();
                        rejectsInvalidMapData();
                        System.out.println("Map persistence smoke tests passed.");
                        return;
                }
                readsLegacyVersionOneMaps();
                readsLegacyVersionTwoGeometryDefaults();
                readsLegacyVersionThreeCorridorDefaults();
                readsVersionFourButtonDefaults();
                readsVersionFiveSkillButtons();
                readsVersionSixCampaignButtonOverrides();
                readsVersionSevenCampaignMessageMigration();
                readsVersionEightButtonDefaults();
                readsVersionNineChanceDefaults();
                campaignActionsHaveEditableDefaultStories();
                enemyProfilesRoundTrip();
                roundTripsCurrentMaps();
                roundTripsLootTablesAndLootButtons();
                gameMapRequiresTheAccessCardOnlyToEnterRoomSix();
                rejectsInvalidMapData();
                prefersTheGameSaveDirectory();
                System.out.println("MapLayout smoke tests passed.");
        }

        private static void gameMapRequiresTheAccessCardOnlyToEnterRoomSix() throws IOException {
                MapLayout map = MapLayout.read(MapLayout.findGameMapFile());
                MapLayout.RoomButton enterRoomSix = map.room(2).buttons.get(0);
                check(enterRoomSix.action == MapLayout.ButtonAction.MOVE
                                && enterRoomSix.targetRoomId == 7
                                && enterRoomSix.requiredItemName.equals("Cartão de acesso nível 2")
                                && enterRoomSix.requiredItemQuantity == 1
                                && !enterRoomSix.failureText.isBlank()
                                && !enterRoomSix.text.isBlank(),
                                "entering room six requires one level-two access card and has both outcomes");
                MapLayout.RoomButton returnToRoomTwo = map.room(7).buttons.get(0);
                check(returnToRoomTwo.action == MapLayout.ButtonAction.MOVE
                                && returnToRoomTwo.targetRoomId == 2
                                && returnToRoomTwo.requiredItemName.isBlank(),
                                "returning from room six does not require the access card");
        }

        private static void readsLegacyVersionOneMaps() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":1,\"nextId\":3,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\",\"text\":\"\"},"
                                + "{\"id\":2,\"title\":\"Nova sala\",\"text\":\"texto\"}]}";
                MapLayout map = MapLayout.parse(legacy);
                check(map.rooms.size() == 2, "v1 room count");
                check(map.room(1).x == 0 && map.room(1).y == -15.5, "v1 default position snapped to grid");
                check(map.room(2).shape == MapLayout.Shape.OCTAGON, "v1 legacy room shape");
                check(map.room(2).width == 12 && map.room(2).height == 10, "v1 legacy room size");
                check(map.connections.contains(new MapLayout.Connection(1, 2)), "v1 default connection");
                check(map.nextId == 3, "v1 nextId");
                check(map.lootTable("room2_crates") != null
                                && map.lootTable("room2_crates").energyCost == 4,
                                "legacy maps receive default campaign loot tables");
                for (MapLayout.Room room : MapLayout.defaultMap().rooms) {
                        check(isOnGrid(room.x - room.width / 2) && isOnGrid(room.x + room.width / 2)
                                        && isOnGrid(room.y - room.height / 2) && isOnGrid(room.y + room.height / 2),
                                        "default room walls align to the grid");
                }
        }

        private static void readsLegacyVersionTwoGeometryDefaults() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":2,\"nextId\":4,"
                                + "\"rooms\":[{\"id\":2,\"title\":\"Sala circular\",\"text\":\"\","
                                + "\"x\":0,\"y\":0,\"visible\":true},{\"id\":3,\"title\":\"Sala grande\","
                                + "\"text\":\"\",\"x\":21,\"y\":0,\"visible\":true}],\"connections\":[]}";
                MapLayout map = MapLayout.parse(legacy);
                check(map.room(2).shape == MapLayout.Shape.OCTAGON, "v2 default room shape");
                check(map.room(2).width == 12 && map.room(2).height == 10, "v2 default room size");
                check(map.room(3).y == 0.5, "v2 wall position snapped to grid");
        }

        private static void readsLegacyVersionThreeCorridorDefaults() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":3,\"nextId\":3,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\",\"text\":\"\"},"
                                + "{\"id\":2,\"title\":\"Sala circular\",\"text\":\"\"}],"
                                + "\"connections\":[{\"from\":1,\"to\":2}]}";
                MapLayout map = MapLayout.parse(legacy);
                MapLayout.Connection connection = map.connections.iterator().next();
                check(connection.corridorWidth == 2.8, "legacy corridor width retains campaign default");
                check(map.room(1).buttons.isEmpty(), "legacy rooms have no custom buttons");
        }

        private static void readsVersionFourButtonDefaults() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":4,\"nextId\":2,"
                                + "\"nextButtonId\":2,\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\","
                                + "\"text\":\"\",\"buttons\":[{\"id\":1,\"label\":\"Ler aviso\","
                                + "\"action\":\"message\",\"text\":\"Olá\",\"targetRoom\":0,"
                                + "\"itemName\":\"\",\"itemQuantity\":1,\"inventoryOperation\":\"add\","
                                + "\"enemy\":\"white_goo\",\"maxUses\":0}]}],\"connections\":[]}";
                MapLayout.RoomButton button = MapLayout.parse(legacy).room(1).buttons.get(0);
                check(button.skillName.equals("Percepção") && button.difficulty == 10
                                && button.failureText.isEmpty(), "v4 buttons receive skill-check defaults");
        }

        private static void readsVersionFiveSkillButtons() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":5,\"nextId\":2,"
                                + "\"nextButtonId\":2,\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\","
                                + "\"text\":\"\",\"buttons\":[{\"id\":1,\"label\":\"Ver passagem\","
                                + "\"action\":\"skill_check\",\"text\":\"Passou\",\"targetRoom\":0,"
                                + "\"itemName\":\"\",\"itemQuantity\":1,\"inventoryOperation\":\"add\","
                                + "\"enemy\":\"white_goo\",\"skill\":\"Acrobacia\",\"difficulty\":14,"
                                + "\"failureText\":\"Falhou\",\"maxUses\":0}]}],\"connections\":[]}";
                MapLayout map = MapLayout.parse(legacy);
                MapLayout.RoomButton button = map.room(1).buttons.get(0);
                check(button.action == MapLayout.ButtonAction.SKILL_CHECK
                                && button.skillName.equals("Acrobacia") && button.difficulty == 14
                                && button.failureText.equals("Falhou"), "v5 skill-check settings retained");
                check(map.room(1).campaignButtonOverrides.isEmpty(),
                                "v5 maps receive no campaign-button overrides");
        }

        private static void readsVersionSixCampaignButtonOverrides() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":6,\"nextId\":2,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\",\"text\":\"\","
                                + "\"campaignButtons\":[{\"id\":\"r1.inspect.ducts\","
                                + "\"label\":\"EXAMINAR DUTOS\",\"visible\":true}]}],\"connections\":[]}";
                MapLayout.CampaignButtonOverride override = MapLayout.parse(legacy).room(1).campaignButtonOverrides
                                .get("r1.inspect.ducts");
                check(override != null && override.label.equals("EXAMINAR DUTOS")
                                && override.visible && override.afterClickDescription.isEmpty()
                                && override.storyOverride.isEmpty(),
                                "v6 campaign overrides default to no custom description");
        }

        private static void readsVersionSevenCampaignMessageMigration() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":7,\"nextId\":2,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\",\"text\":\"\","
                                + "\"campaignButtons\":[{\"id\":\"r1.inspect.ducts\","
                                + "\"label\":\"DUTOS\",\"visible\":true,"
                                + "\"description\":\"Mensagem após o clique\"}]}],\"connections\":[]}";
                MapLayout.CampaignButtonOverride override = MapLayout.parse(legacy).room(1).campaignButtonOverrides
                                .get("r1.inspect.ducts");
                check(override != null
                                && override.afterClickDescription.equals("Mensagem após o clique")
                                && override.storyOverride.isEmpty(),
                                "v7 after-click messages are retained separately from story overrides");
        }

        private static void readsVersionEightButtonDefaults() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":8,\"nextId\":2,"
                                + "\"nextButtonId\":2,\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\","
                                + "\"text\":\"\",\"buttons\":[{\"id\":1,\"label\":\"Ler aviso\","
                                + "\"action\":\"message\",\"text\":\"Olá\",\"targetRoom\":0,"
                                + "\"itemName\":\"\",\"itemQuantity\":1,\"inventoryOperation\":\"add\","
                                + "\"enemy\":\"white_goo\",\"skill\":\"Percepção\",\"difficulty\":10,"
                                + "\"failureText\":\"\",\"maxUses\":0}]}],\"connections\":[]}";
                MapLayout.RoomButton button = MapLayout.parse(legacy).room(1).buttons.get(0);
                check(button.energyCost == 0 && button.requiredItemName.isEmpty()
                                && button.requiredItemQuantity == 1 && button.requiredSkillName.isEmpty()
                                && button.requiredSkillValue == 0
                                && button.requiredProgress == MapLayout.CampaignProgressRequirement.NONE
                                && button.hpEffect == 0 && button.energyEffect == 0
                                && button.infectionEffect == 0 && button.daysEffect == 0,
                                "v8 buttons receive neutral requirement and effect defaults");
        }

        private static void readsVersionNineChanceDefaults() {
                String legacy = "{\"format\":\"changed-rpg-map\",\"version\":9,\"nextId\":2,"
                                + "\"nextButtonId\":2,\"rooms\":[{\"id\":1,\"title\":\"Sala inicial\","
                                + "\"text\":\"\",\"buttons\":[{\"id\":1,\"label\":\"Ler aviso\","
                                + "\"action\":\"message\",\"text\":\"Olá\",\"targetRoom\":0,"
                                + "\"itemName\":\"\",\"itemQuantity\":1,\"inventoryOperation\":\"add\","
                                + "\"enemy\":\"white_goo\",\"skill\":\"Percepção\",\"difficulty\":10,"
                                + "\"failureText\":\"\",\"maxUses\":0,\"energyCost\":0,"
                                + "\"requiredItemName\":\"\",\"requiredItemQuantity\":1,"
                                + "\"requiredSkillName\":\"\",\"requiredSkillValue\":0,"
                                + "\"requiredProgress\":\"NONE\",\"hpEffect\":0,\"energyEffect\":0,"
                                + "\"infectionEffect\":0,\"daysEffect\":0}]}],\"connections\":[]}";
                MapLayout.RoomButton button = MapLayout.parse(legacy).room(1).buttons.get(0);
                check(button.chancePercent == 50, "v9 buttons receive a default chance percentage");
        }

        private static void campaignActionsHaveEditableDefaultStories() {
                for (MapLayout.CampaignButtonDefinition button : MapLayout.CAMPAIGN_BUTTONS) {
                        check(!button.defaultDescription.isBlank(),
                                        "campaign action has an editable default story: " + button.id);
                }
        }

        private static void enemyProfilesRoundTrip() {
                MapLayout map = MapLayout.defaultMap();
                MapLayout.EnemyDefinition enemy = new MapLayout.EnemyDefinition(
                                "custom_stalker", "Perseguidor", 37, "Ele observa você em silêncio.");
                MapLayout.EnemyAbility ability = new MapLayout.EnemyAbility("Investida");
                ability.chancePercent = 65;
                ability.damageDice = "2d6+1";
                ability.infection = 12;
                ability.healingDice = "1d4";
                ability.nextActionBonus = 3;
                ability.narrative = "A criatura avança contra você.";
                ability.failureDescription = "A criatura erra a investida.";
                ability.deathEnding = "A investida derruba você. GAME OVER.";
                ability.debuffStatuses.add("Destreza");
                ability.debuffSkills.add("Furtividade");
                ability.playerDebuffAmount = 2;
                ability.playerDebuffTurns = 3;
                enemy.abilities.add(ability);
                map.enemies.put(enemy.id, enemy);

                MapLayout.RoomButton button = new MapLayout.RoomButton(1, "Chamar perseguidor");
                button.action = MapLayout.ButtonAction.COMBAT;
                button.enemyId = enemy.id;
                MapLayout.Room room = map.room(1);
                room.buttons.add(button);
                map.nextButtonId = 2;

                MapLayout restored = MapLayout.parse(map.toJson());
                MapLayout.EnemyDefinition restoredEnemy = restored.enemies.get(enemy.id);
                MapLayout.EnemyAbility restoredAbility = restoredEnemy.abilities.get(0);
                check(restoredEnemy.name.equals("Perseguidor") && restoredEnemy.maxHp == 37
                                && restoredEnemy.openingText.equals(enemy.openingText),
                                "custom enemy profile retained");
                check(restoredAbility.name.equals("Investida")
                                && restoredAbility.chancePercent == 65
                                && restoredAbility.damageDice.equals("2d6+1")
                                && restoredAbility.infection == 12
                                && restoredAbility.healingDice.equals("1d4")
                                && restoredAbility.nextActionBonus == 3
                                && restoredAbility.narrative.equals(ability.narrative)
                                && restoredAbility.failureDescription.equals(ability.failureDescription)
                                && restoredAbility.debuffStatuses.equals(ability.debuffStatuses)
                                && restoredAbility.debuffSkills.equals(ability.debuffSkills)
                                && restoredAbility.playerDebuffAmount == 2
                                && restoredAbility.playerDebuffTurns == 3
                                && restoredAbility.deathEnding.equals(ability.deathEnding),
                                "custom enemy effects, debuffs, failure, and death story retained");
                check(restored.enemies.get("white_goo").abilities.get(0).deathEnding.length() > 500
                                && restored.enemies.get("knight_latex").abilities.get(0).deathEnding
                                                .contains("sangue escorrendo"),
                                "default enemies retain their complete death scenes");
                check(restored.room(1).buttons.get(0).enemyId.equals(enemy.id),
                                "combat button retains the selected enemy profile");
        }

        private static void roundTripsCurrentMaps() throws IOException {
                MapLayout map = MapLayout.defaultMap();
                MapLayout.Room room = new MapLayout.Room(7, "Oficina \"B\"", "linha 1\nlinha 2",
                                38.5, 6, false, MapLayout.Shape.OCTAGON, 19.5, 8.5);
                map.rooms.add(room);
                map.nextId = 8;
                map.addConnection(2, 7, 3.5);
                MapLayout.RoomButton moveButton = new MapLayout.RoomButton(1, "Voltar ao laboratório");
                moveButton.action = MapLayout.ButtonAction.MOVE;
                moveButton.targetRoomId = 2;
                moveButton.maxUses = 4;
                moveButton.text = "Você retorna ao laboratório.";
                moveButton.energyCost = 3;
                moveButton.requiredItemName = "Chave";
                moveButton.requiredItemQuantity = 2;
                moveButton.requiredSkillName = "Furtividade";
                moveButton.requiredSkillValue = 4;
                moveButton.requiredProgress = MapLayout.CampaignProgressRequirement.KNIGHT_DEFEATED;
                moveButton.hpEffect = 2;
                moveButton.energyEffect = -1;
                moveButton.infectionEffect = -5;
                moveButton.daysEffect = 2;
                room.buttons.add(moveButton);
                MapLayout.RoomButton inventoryButton = new MapLayout.RoomButton(2, "Retirar chave");
                inventoryButton.action = MapLayout.ButtonAction.INVENTORY;
                inventoryButton.inventoryOperation = MapLayout.InventoryOperation.REMOVE;
                inventoryButton.itemName = "Chave";
                inventoryButton.itemQuantity = 2;
                room.buttons.add(inventoryButton);
                MapLayout.RoomButton combatButton = new MapLayout.RoomButton(3, "Ativar sentinela");
                combatButton.action = MapLayout.ButtonAction.COMBAT;
                combatButton.enemyType = MapLayout.EnemyType.KNIGHT_LATEX;
                combatButton.maxUses = 1;
                room.buttons.add(combatButton);
                MapLayout.RoomButton skillButton = new MapLayout.RoomButton(4, "Abrir a porta");
                skillButton.action = MapLayout.ButtonAction.SKILL_CHECK;
                skillButton.skillName = "Acrobacia";
                skillButton.difficulty = 17;
                skillButton.text = "Você passa pela abertura.";
                skillButton.failureText = "Você escorrega e precisa tentar outra vez.";
                room.buttons.add(skillButton);
                MapLayout.RoomButton chanceButton = new MapLayout.RoomButton(5, "Tentar abrir a caixa");
                chanceButton.action = MapLayout.ButtonAction.CHANCE_CHECK;
                chanceButton.chancePercent = 73;
                chanceButton.text = "A fechadura cede.";
                chanceButton.failureText = "A fechadura continua travada.";
                room.buttons.add(chanceButton);
                String campaignDescription = "Você examina os dutos.\nA passagem está livre: \"por enquanto\".";
                map.room(1).campaignButtonOverrides.put("r1.inspect.ducts",
                                new MapLayout.CampaignButtonOverride(
                                                "EXAMINAR OS DUTOS", false, "", campaignDescription));
                map.nextButtonId = 6;
                Path directory = Files.createTempDirectory("changed-rpg-map-test-");
                Path file = directory.resolve(MapLayout.FILE_NAME);
                MapLayout restored;
                try {
                        map.write(file);
                        restored = MapLayout.read(file);
                } finally {
                        Files.deleteIfExists(file);
                        Files.deleteIfExists(directory);
                }

                MapLayout.Room restoredRoom = restored.room(7);
                check(restoredRoom != null, "custom room retained");
                check(restoredRoom.title.equals(room.title), "quoted title retained");
                check(restoredRoom.text.equals(room.text), "multiline text retained");
                check(restoredRoom.x == 38.75 && restoredRoom.y == 6.25, "custom walls snapped to grid");
                check(!restoredRoom.visible, "visibility retained");
                check(restoredRoom.shape == MapLayout.Shape.OCTAGON, "custom shape retained");
                check(restoredRoom.width == 19.5 && restoredRoom.height == 8.5, "custom size retained");
                check(isOnGrid(restoredRoom.x - restoredRoom.width / 2)
                                && isOnGrid(restoredRoom.y - restoredRoom.height / 2), "custom wall alignment");
                check(restored.connections.contains(new MapLayout.Connection(2, 7)), "custom connection retained");
                check(restored.connections.stream()
                                .filter(connection -> connection.fromId == 2 && connection.toId == 7)
                                .findFirst().get().corridorWidth == 3.5, "custom corridor width retained");
                check(restored.nextButtonId == 6, "next button ID retained");
                check(restoredRoom.buttons.size() == 5, "room buttons retained");
                MapLayout.RoomButton restoredMove = restoredRoom.buttons.get(0);
                check(restoredMove.action == MapLayout.ButtonAction.MOVE
                                && restoredMove.targetRoomId == 2 && restoredMove.maxUses == 4
                                && restoredMove.text.equals(moveButton.text)
                                && restoredMove.energyCost == 3
                                && restoredMove.requiredItemName.equals("Chave")
                                && restoredMove.requiredItemQuantity == 2
                                && restoredMove.requiredSkillName.equals("Furtividade")
                                && restoredMove.requiredSkillValue == 4
                                && restoredMove.requiredProgress == MapLayout.CampaignProgressRequirement.KNIGHT_DEFEATED
                                && restoredMove.hpEffect == 2 && restoredMove.energyEffect == -1
                                && restoredMove.infectionEffect == -5 && restoredMove.daysEffect == 2,
                                "movement button requirements, costs and effects retained");
                MapLayout.RoomButton restoredInventory = restoredRoom.buttons.get(1);
                check(restoredInventory.inventoryOperation == MapLayout.InventoryOperation.REMOVE
                                && restoredInventory.itemName.equals("Chave")
                                && restoredInventory.itemQuantity == 2, "inventory button retained");
                MapLayout.RoomButton restoredCombat = restoredRoom.buttons.get(2);
                check(restoredCombat.enemyType == MapLayout.EnemyType.KNIGHT_LATEX
                                && restoredCombat.maxUses == 1, "combat button and use limit retained");
                MapLayout.RoomButton restoredSkill = restoredRoom.buttons.get(3);
                check(restoredSkill.action == MapLayout.ButtonAction.SKILL_CHECK
                                && restoredSkill.skillName.equals("Acrobacia")
                                && restoredSkill.difficulty == 17
                                && restoredSkill.failureText.equals(skillButton.failureText),
                                "skill check settings retained");
                MapLayout.RoomButton restoredChance = restoredRoom.buttons.get(4);
                check(restoredChance.action == MapLayout.ButtonAction.CHANCE_CHECK
                                && restoredChance.chancePercent == 73
                                && restoredChance.text.equals(chanceButton.text)
                                && restoredChance.failureText.equals(chanceButton.failureText),
                                "chance-check branches and narratives retained");
                MapLayout.CampaignButtonOverride restoredCampaign = restored.room(1).campaignButtonOverrides
                                .get("r1.inspect.ducts");
                check(restoredCampaign != null && !restoredCampaign.visible
                                && restoredCampaign.label.equals("EXAMINAR OS DUTOS")
                                && restoredCampaign.storyOverride.equals(campaignDescription)
                                && restoredCampaign.afterClickDescription.isEmpty(),
                                "campaign button label, visibility, and story override retained");
        }

        private static void roundTripsLootTablesAndLootButtons() throws IOException {
                MapLayout map = MapLayout.defaultMap();
                MapLayout.LootTable custom = new MapLayout.LootTable("custom_loot_test", "Caixa de teste");
                custom.energyCost = 6;
                custom.repeatEnergyCost = 3;
                custom.maxUses = 4;
                custom.maxItems = 3;
                custom.drawsPerUse = 2;
                custom.allowDuplicates = true;
                custom.testSkillName = "Acrobacia";
                custom.testDifficulty = 14;
                custom.rareMinScore = 16;
                custom.rareChance = 61;
                custom.entries.add(new MapLayout.LootEntry("Chave especial",
                                MapLayout.LootRarity.RARE, 3, 1, 2));
                map.lootTables.put(custom.id, custom);

                MapLayout.RoomButton lootButton = new MapLayout.RoomButton(1, "Abrir caixa");
                lootButton.action = MapLayout.ButtonAction.LOOT;
                lootButton.lootTableId = custom.id;
                lootButton.energyCost = 2;
                lootButton.failureText = "A caixa continua fechada.";
                map.room(2).buttons.add(lootButton);
                map.nextButtonId = 2;

                Path directory = Files.createTempDirectory("changed-rpg-loot-test-");
                Path file = directory.resolve(MapLayout.FILE_NAME);
                MapLayout restored;
                try {
                        map.write(file);
                        restored = MapLayout.read(file);
                } finally {
                        Files.deleteIfExists(file);
                        Files.deleteIfExists(directory);
                }

                MapLayout.LootTable restoredTable = restored.lootTable(custom.id);
                check(restoredTable != null && restoredTable.name.equals("Caixa de teste")
                                && restoredTable.energyCost == 6 && restoredTable.repeatEnergyCost == 3
                                && restoredTable.maxUses == 4 && restoredTable.maxItems == 3
                                && restoredTable.drawsPerUse == 2 && restoredTable.allowDuplicates
                                && restoredTable.testSkillName.equals("Acrobacia")
                                && restoredTable.testDifficulty == 14 && restoredTable.rareMinScore == 16
                                && restoredTable.rareChance == 61,
                                "custom loot table settings retained");
                MapLayout.LootEntry restoredEntry = restoredTable.entries.get(0);
                check(restoredEntry.itemName.equals("Chave especial")
                                && restoredEntry.rarity == MapLayout.LootRarity.RARE
                                && restoredEntry.weight == 3 && restoredEntry.minAmount == 1
                                && restoredEntry.maxAmount == 2, "loot item rarity, weight, and amount retained");
                MapLayout.RoomButton restoredButton = restored.room(2).buttons.get(0);
                check(restoredButton.action == MapLayout.ButtonAction.LOOT
                                && restoredButton.lootTableId.equals(custom.id)
                                && restoredButton.energyCost == 2
                                && restoredButton.failureText.equals("A caixa continua fechada."),
                                "loot button configuration retained");
        }

        private static void rejectsInvalidMapData() {
                String invalid = "{\"format\":\"changed-rpg-map\",\"version\":2,\"nextId\":2,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala\",\"text\":\"\","
                                + "\"x\":0,\"y\":0,\"visible\":true}],"
                                + "\"connections\":[{\"from\":1,\"to\":9}]}";
                expectInvalid(() -> MapLayout.parse(invalid));
                String invalidShape = "{\"format\":\"changed-rpg-map\",\"version\":3,\"nextId\":2,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala\",\"text\":\"\","
                                + "\"x\":0,\"y\":0,\"visible\":true,\"shape\":\"circle\","
                                + "\"width\":12,\"height\":10}],\"connections\":[]}";
                String invalidSize = "{\"format\":\"changed-rpg-map\",\"version\":3,\"nextId\":2,"
                                + "\"rooms\":[{\"id\":1,\"title\":\"Sala\",\"text\":\"\","
                                + "\"x\":0,\"y\":0,\"visible\":true,\"shape\":\"rectangle\","
                                + "\"width\":120,\"height\":10}],\"connections\":[]}";
                expectInvalid(() -> MapLayout.parse(invalidShape));
                expectInvalid(() -> MapLayout.parse(invalidSize));
                expectInvalid(() -> MapLayout.parse("{"));
                MapLayout invalidEnemyDice = MapLayout.defaultMap();
                invalidEnemyDice.enemies.get("white_goo").abilities.get(0).damageDice = "21d1000";
                expectInvalid(invalidEnemyDice::validate);
                MapLayout invalidEnemyDebuff = MapLayout.defaultMap();
                MapLayout.EnemyAbility invalidDebuff = invalidEnemyDebuff.enemies.get("white_goo").abilities.get(0);
                invalidDebuff.debuffSkills.add("Perícia inexistente");
                invalidDebuff.playerDebuffAmount = 1;
                invalidDebuff.playerDebuffTurns = 2;
                expectInvalid(invalidEnemyDebuff::validate);
                MapLayout invalidWidth = MapLayout.defaultMap();
                invalidWidth.connections.iterator().next().corridorWidth = 10.1;
                expectInvalid(invalidWidth::validate);
                MapLayout invalidMove = MapLayout.defaultMap();
                MapLayout.RoomButton button = new MapLayout.RoomButton(1, "Movimento inválido");
                button.action = MapLayout.ButtonAction.MOVE;
                button.targetRoomId = 3;
                invalidMove.room(1).buttons.add(button);
                invalidMove.nextButtonId = 2;
                expectInvalid(invalidMove::validate);
                MapLayout invalidPosition = MapLayout.defaultMap();
                invalidPosition.rooms.add(new MapLayout.Room(7, "Sala inválida", "",
                                Double.NaN, 0, true));
                invalidPosition.nextId = 8;
                expectInvalid(invalidPosition::validate);
                MapLayout invalidSkill = MapLayout.defaultMap();
                MapLayout.RoomButton skillButton = new MapLayout.RoomButton(1, "Teste inválido");
                skillButton.action = MapLayout.ButtonAction.SKILL_CHECK;
                skillButton.skillName = "Perícia inexistente";
                invalidSkill.room(1).buttons.add(skillButton);
                invalidSkill.nextButtonId = 2;
                expectInvalid(invalidSkill::validate);
                MapLayout invalidButtonEffect = MapLayout.defaultMap();
                MapLayout.RoomButton effectButton = new MapLayout.RoomButton(1, "Efeito inválido");
                effectButton.daysEffect = 366;
                invalidButtonEffect.room(1).buttons.add(effectButton);
                invalidButtonEffect.nextButtonId = 2;
                expectInvalid(invalidButtonEffect::validate);
                MapLayout invalidLootButton = MapLayout.defaultMap();
                MapLayout.RoomButton lootButton = new MapLayout.RoomButton(1, "Caixa sem tabela");
                lootButton.action = MapLayout.ButtonAction.LOOT;
                lootButton.lootTableId = "missing_table";
                invalidLootButton.room(1).buttons.add(lootButton);
                invalidLootButton.nextButtonId = 2;
                expectInvalid(invalidLootButton::validate);
                MapLayout invalidCampaignButton = MapLayout.defaultMap();
                invalidCampaignButton.room(1).campaignButtonOverrides.put("r2.documents.open",
                                new MapLayout.CampaignButtonOverride("Abrir documentos", true));
                expectInvalid(invalidCampaignButton::validate);
                MapLayout invalidCampaignDescription = MapLayout.defaultMap();
                invalidCampaignDescription.room(1).campaignButtonOverrides.put("r1.inspect.ducts",
                                new MapLayout.CampaignButtonOverride("Examinar", true, "x".repeat(12001)));
                expectInvalid(invalidCampaignDescription::validate);
                MapLayout invalidCampaignStory = MapLayout.defaultMap();
                invalidCampaignStory.room(1).campaignButtonOverrides.put("r1.inspect.ducts",
                                new MapLayout.CampaignButtonOverride("Examinar", true, "", "x".repeat(12001)));
                expectInvalid(invalidCampaignStory::validate);
        }

        private static void prefersTheGameSaveDirectory() {
                Path gameJar = Paths.get("the rpg", "RPG.jar").toAbsolutePath().normalize();
                if (Files.isRegularFile(gameJar)) {
                        Path expected = gameJar.getParent().resolve("save").resolve(MapLayout.FILE_NAME);
                        check(MapLayout.findGameMapFile().equals(expected),
                                        "editor map path points beside the game instead of workspace saves");
                }
        }

        private static void expectInvalid(Runnable action) {
                try {
                        action.run();
                        throw new AssertionError("Expected invalid map data to be rejected.");
                } catch (IllegalArgumentException expected) {
                        // Expected validation failure.
                }
        }

        private static void check(boolean condition, String description) {
                if (!condition)
                        throw new AssertionError("Failed: " + description);
        }

        private static boolean isOnGrid(double edge) {
                return Math.abs(edge - Math.rint(edge)) < 0.0000001;
        }
}
