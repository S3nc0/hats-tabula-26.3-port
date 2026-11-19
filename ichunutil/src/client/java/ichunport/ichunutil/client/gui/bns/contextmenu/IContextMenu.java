package ichunport.ichunutil.client.gui.bns.contextmenu;

import ichunport.ichunutil.client.gui.bns.BnsText;
import ichunport.ichunutil.client.gui.bns.window.view.element.ElementList;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public interface IContextMenu<M, I>
{
    @NotNull List<I> getObjects();
    @NotNull BiConsumer<M, ElementList.Item<I>> getReceiver();
    default @NotNull Function<I, List<String>> getNameProvider() {return BnsText::getInterpretedInfo;}
}
