package dev.symo.actualgenerators.compat.guideme;

import dev.symo.actualgenerators.Numbers;
import guideme.color.ConstantColor;
import guideme.color.SymbolicColor;
import guideme.compiler.PageCompiler;
import guideme.compiler.tags.BlockTagCompiler;
import guideme.document.LytRect;
import guideme.document.block.AlignItems;
import guideme.document.block.LytBlock;
import guideme.document.block.LytBlockContainer;
import guideme.document.block.LytBox;
import guideme.document.block.LytHBox;
import guideme.document.block.LytParagraph;
import guideme.document.block.LytVBox;
import guideme.document.interaction.InteractiveElement;
import guideme.layout.LayoutContext;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.libs.mdast.mdx.model.MdxJsxFlowElement;
import guideme.libs.mdast.mdx.model.MdxJsxTextElement;
import guideme.libs.mdast.model.MdAstNode;
import guideme.scene.CameraSettings;
import guideme.scene.GuidebookScene;
import guideme.scene.LytGuidebookScene;
import guideme.scene.LytItemImage;
import guideme.style.BorderStyle;
import guideme.ui.GuideUiHost;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector2i;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@code <Multiblock id="refinery"> annotations </Multiblock>}: a multiblock to turn round, with a button for each size it can be
 * built in, and beside it how many of which block that size takes. The structures are the ones datagen wrote
 * ({@code structures/refinery_1.snbt} and on, or {@code structures/depot.snbt} for one size), and the list is counted from the
 * very blocks in the picture.
 */
final class MultiblockTag extends BlockTagCompiler {
    /** The room a picture may take, whatever the size of the machine. */
    private static final float MOST_WIDE = 176;
    private static final float MOST_HIGH = 190;
    private static final float CLOSEST = 5;
    private static final int BETWEEN = 8;
    /** With less room than this beside the picture, the list goes below it. */
    private static final int LEAST_FOR_A_LIST = 110;

    @Override
    public Set<String> getTagNames() {
        return Set.of("Multiblock");
    }

    @Override
    protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields tag) {
        String id = tag.getAttributeString("id", "");
        List<Size> sizes = new ArrayList<>();
        for (String structure : structures(compiler, id)) {
            Size size = size(compiler, structure, tag);
            if (size == null) {
                parent.appendError(compiler, "The structure " + structure + " cannot be shown", tag);
                return;
            }
            sizes.add(size);
        }
        if (sizes.isEmpty()) {
            parent.appendError(compiler, "There is no structure of a multiblock \"" + id + "\"", tag);
            return;
        }
        parent.append(new Sizes(sizes));
    }

    private static List<String> structures(PageCompiler compiler, String id) {
        List<String> found = new ArrayList<>();
        for (int number = 1; isThere(compiler, id + "_" + number); number++) {
            found.add(id + "_" + number);
        }
        if (found.isEmpty() && isThere(compiler, id)) {
            found.add(id);
        }
        return found;
    }

    private static boolean isThere(PageCompiler compiler, String structure) {
        return compiler.loadAsset(ResourceLocation.fromNamespaceAndPath(compiler.getPageId().getNamespace(),
                "structures/" + structure + ".snbt")) != null;
    }

    /** GuideME's own scene of one size, moved as close as the room allows; null when it drew an error in place of it. */
    private static Size size(PageCompiler compiler, String structure, MdxJsxElementFields tag) {
        MdxJsxFlowElement picture = element("GameScene");
        picture.addAttribute("zoom", "1");
        picture.addAttribute("interactive", true);
        MdxJsxFlowElement blocks = element("ImportStructure");
        blocks.addAttribute("src", "/structures/" + structure + ".snbt");
        picture.addChild(blocks);
        MdxJsxFlowElement camera = element("IsometricCamera");
        camera.addAttribute("yaw", "225");
        camera.addAttribute("pitch", "30");
        picture.addChild(camera);
        for (var child : tag.children()) {
            if (child instanceof MdAstNode node) {
                picture.addChild(node);
            }
        }
        LytVBox drawn = new LytVBox();
        compiler.compileBlockContext(List.of(picture), drawn);
        if (drawn.getChildren().size() != 1 || !(drawn.getChildren().getFirst() instanceof LytGuidebookScene scene)) {
            return null;
        }
        List<BlockPos> filled = scene.getScene().getLevel().getFilledBlocks().map(BlockPos::immutable).toList();
        if (filled.isEmpty()) {
            return null;
        }
        drawn.removeChild(scene);
        comeCloser(scene);
        String sides = Numbers.sides(span(filled.stream().mapToInt(BlockPos::getX).toArray()),
                span(filled.stream().mapToInt(BlockPos::getY).toArray()), span(filled.stream().mapToInt(BlockPos::getZ).toArray()));
        return new Size(sides, new Beside(scene, materials(compiler, scene.getScene(), filled, sides)));
    }

    private static MdxJsxFlowElement element(String name) {
        return new MdxJsxFlowElement(name, new ArrayList<>());
    }

    private static int span(int[] places) {
        int least = Integer.MAX_VALUE;
        int most = Integer.MIN_VALUE;
        for (int place : places) {
            least = Math.min(least, place);
            most = Math.max(most, place);
        }
        return most - least + 1;
    }

    private static void comeCloser(LytGuidebookScene picture) {
        GuidebookScene scene = picture.getScene();
        CameraSettings camera = scene.getCameraSettings();
        float closer = Math.min(CLOSEST, Math.min(MOST_WIDE / picture.getPreferredSize().width(), MOST_HIGH / picture.getPreferredSize().height()));
        camera.setZoom(closer);
        camera.setOffsetX(0);
        camera.setOffsetY(0);
        scene.centerScene();
        picture.setScene(scene);
    }

    /** "16 Refractory", a line each with its picture and a link, the most of one kind first. */
    private static LytVBox materials(PageCompiler compiler, GuidebookScene scene, List<BlockPos> filled, String sides) {
        Map<Item, Integer> counted = new LinkedHashMap<>();
        for (BlockPos pos : filled) {
            Item item = scene.getLevel().getBlockState(pos).getBlock().asItem();
            if (item != Items.AIR) {
                counted.merge(item, 1, Integer::sum);
            }
        }
        LytVBox list = new LytVBox();
        list.setGap(1);
        LytParagraph title = LytParagraph.of(I18n.get("guide.actualgenerators.materials", sides));
        title.setMarginBottom(2);
        list.append(title);
        counted.entrySet().stream().sorted(Map.Entry.<Item, Integer>comparingByValue(Comparator.reverseOrder())
                .thenComparing(entry -> entry.getKey().getDescription().getString())).forEach(entry -> {
            LytHBox line = new LytHBox();
            line.setGap(4);
            line.setWrap(false);
            line.setAlignItems(AlignItems.CENTER);
            LytItemImage picture = new LytItemImage();
            picture.setItem(new ItemStack(entry.getKey()));
            line.append(picture);
            LytParagraph name = new LytParagraph();
            name.appendText(Numbers.grouped(entry.getValue()) + " ");
            MdxJsxTextElement link = new MdxJsxTextElement("ItemLink", new ArrayList<>());
            link.addAttribute("id", BuiltInRegistries.ITEM.getKey(entry.getKey()).toString());
            compiler.compileFlowContext(List.of(link), name);
            line.append(name);
            list.append(line);
        });
        return list;
    }

    private record Size(String sides, LytBlock shown) {
    }

    /** The picture, and the list beside it or, in a narrow window, below it. */
    private static final class Beside extends LytBox {
        private final LytBlock picture;
        private final LytBlock list;

        Beside(LytBlock picture, LytBlock list) {
            this.picture = picture;
            this.list = list;
            append(picture);
            append(list);
        }

        @Override
        protected LytRect computeBoxLayout(LayoutContext context, int x, int y, int width) {
            LytRect left = picture.layout(context, x, y, width);
            int room = width - left.width() - BETWEEN;
            LytRect right = room >= LEAST_FOR_A_LIST ? list.layout(context, left.right() + BETWEEN, y, room)
                    : list.layout(context, x, left.bottom() + BETWEEN, width);
            return new LytRect(x, y, width, Math.max(left.bottom(), right.bottom()) - y);
        }
    }

    /**
     * A row of buttons and what belongs to the one pressed. Every size is laid out in the same place and the box is as high as
     * the highest: the page below stays where it is when another is pressed, and nothing is laid out again.
     */
    private static final class Sizes extends LytBox {
        private final List<Button> buttons = new ArrayList<>();
        private final List<LytBlock> shown = new ArrayList<>();

        Sizes(List<Size> sizes) {
            setMarginBottom(GuideCompat.BELOW);
            for (Size size : sizes) {
                if (sizes.size() > 1) {
                    Button button = new Button(this, buttons.size(), size.sides());
                    buttons.add(button);
                    append(button);
                }
                shown.add(size.shown());
                append(size.shown());
            }
            show(0);
        }

        private void show(int size) {
            for (int number = 0; number < shown.size(); number++) {
                // Out of what is drawn and clicked; it still belongs to this box, so that it keeps the page's style.
                children.remove(shown.get(number));
            }
            children.add(shown.get(size));
            for (int number = 0; number < buttons.size(); number++) {
                buttons.get(number).light(number == size);
            }
        }

        @Override
        protected LytRect computeBoxLayout(LayoutContext context, int x, int y, int width) {
            int below = y;
            int nextX = x;
            for (Button button : buttons) {
                LytRect bounds = button.layout(context, nextX, y, width);
                nextX = bounds.right() + 3;
                below = Math.max(below, bounds.bottom() + 4);
            }
            int bottom = below;
            for (LytBlock size : shown) {
                bottom = Math.max(bottom, size.layout(context, x, below, width).bottom());
            }
            return new LytRect(x, y, width, bottom - y);
        }

        @Override
        protected void onLayoutMoved(int right, int down) {
            super.onLayoutMoved(right, down);
            for (LytBlock size : shown) {
                if (!children.contains(size)) {
                    size.setLayoutPos(new Vector2i(size.getBounds().x() + right, size.getBounds().y() + down));
                }
            }
        }
    }

    private static final class Button extends LytVBox implements InteractiveElement {
        private static final ConstantColor TEXT = new ConstantColor(0xFFFFFFFF);

        private final Sizes sizes;
        private final int number;
        private final LytParagraph text;

        Button(Sizes sizes, int number, String sides) {
            this.sizes = sizes;
            this.number = number;
            this.text = LytParagraph.of(sides);
            setPadding(3);
            setBorder(new BorderStyle(SymbolicColor.TABLE_BORDER, 1));
            append(text);
        }

        private void light(boolean on) {
            setBackgroundColor(on ? SymbolicColor.NAVBAR_ROW_HOVER : SymbolicColor.BLOCKQUOTE_BACKGROUND);
            text.modifyStyle(style -> style.color(on ? TEXT : SymbolicColor.GRAY));
        }

        @Override
        public boolean mouseClicked(GuideUiHost screen, int x, int y, int button) {
            if (button != 0) {
                return false;
            }
            sizes.show(number);
            return true;
        }
    }
}
