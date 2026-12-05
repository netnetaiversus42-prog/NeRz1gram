package org.telegram.messenger;

import java.util.ArrayList;

import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

/** Deletes only messages authored by the currently logged-in user in the selected dialog. */
public final class NerzBulldozer {

    private static final int BATCH_SIZE = 100;
    private static final long BATCH_DELAY_MS = 450;

    public interface BulldozerCallback {
        void onProgress(int deletedCount);
        void onComplete(int totalDeleted);
    }

    private NerzBulldozer() {
    }

    public static void startBulldozer(int currentAccount, long dialogId, BulldozerCallback callback) {
        if (!NerzConfig.bulldozerEnabled
                || currentAccount < 0
                || currentAccount >= UserConfig.MAX_ACCOUNT_COUNT
                || dialogId == 0
                || !UserConfig.getInstance(currentAccount).isClientActivated()) {
            complete(callback, 0);
            return;
        }
        searchAndDeleteBatch(currentAccount, dialogId, 0, 0, callback);
    }

    private static void searchAndDeleteBatch(int currentAccount, long dialogId, int offsetId,
                                              int totalDeleted, BulldozerCallback callback) {
        MessagesController messagesController = MessagesController.getInstance(currentAccount);
        ConnectionsManager connectionsManager = ConnectionsManager.getInstance(currentAccount);
        UserConfig userConfig = UserConfig.getInstance(currentAccount);

        TLRPC.TL_messages_search req = new TLRPC.TL_messages_search();
        req.peer = messagesController.getInputPeer(dialogId);
        if (req.peer == null) {
            complete(callback, totalDeleted);
            return;
        }
        req.q = "";
        req.filter = new TLRPC.TL_inputMessagesFilterEmpty();
        req.from_id = messagesController.getInputPeer(userConfig.getClientUserId());
        req.limit = BATCH_SIZE;
        req.offset_id = offsetId;

        connectionsManager.sendRequest(req, (response, error) -> {
            if (error != null || !(response instanceof TLRPC.messages_Messages)) {
                complete(callback, totalDeleted);
                return;
            }

            TLRPC.messages_Messages result = (TLRPC.messages_Messages) response;
            if (result.messages == null || result.messages.isEmpty()) {
                complete(callback, totalDeleted);
                return;
            }

            ArrayList<Integer> idsToDelete = new ArrayList<>();
            int nextOffset = 0;
            long selfId = userConfig.getClientUserId();
            for (TLRPC.Message message : result.messages) {
                if (message == null) {
                    continue;
                }
                if (nextOffset == 0 || message.id < nextOffset) {
                    nextOffset = message.id;
                }
                boolean authoredByCurrentUser = message.out
                        || message.from_id instanceof TLRPC.TL_peerUser
                        && message.from_id.user_id == selfId;
                if (message.id > 0 && authoredByCurrentUser
                        && MessageObject.getDialogId(message) == dialogId) {
                    idsToDelete.add(message.id);
                }
            }

            if (!idsToDelete.isEmpty()) {
                // MessagesController handles the appropriate delete request for users, groups and channels.
                messagesController.deleteMessages(idsToDelete, null, null, dialogId, 0, true, 0);
            }

            int updatedTotal = totalDeleted + idsToDelete.size();
            progress(callback, updatedTotal);

            boolean hasMore = result.messages.size() >= BATCH_SIZE;
            boolean offsetAdvanced = nextOffset > 0 && (offsetId == 0 || nextOffset < offsetId);
            if (!hasMore || !offsetAdvanced) {
                complete(callback, updatedTotal);
                return;
            }

            Utilities.globalQueue.postRunnable(
                    () -> searchAndDeleteBatch(currentAccount, dialogId, nextOffset, updatedTotal, callback),
                    BATCH_DELAY_MS);
        });
    }

    private static void progress(BulldozerCallback callback, int deletedCount) {
        if (callback != null) {
            AndroidUtilities.runOnUIThread(() -> callback.onProgress(deletedCount));
        }
    }

    private static void complete(BulldozerCallback callback, int totalDeleted) {
        if (callback != null) {
            AndroidUtilities.runOnUIThread(() -> callback.onComplete(totalDeleted));
        }
    }
}
