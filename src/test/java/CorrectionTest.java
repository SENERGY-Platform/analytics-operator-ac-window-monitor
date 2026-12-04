/*
 * Copyright 2026 InfAI (CC SES)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import org.infai.ses.senergy.models.DeviceMessageModel;
import org.infai.ses.senergy.models.MessageModel;
import org.infai.ses.senergy.operators.Config;
import org.infai.ses.senergy.operators.Helper;
import org.infai.ses.senergy.operators.Message;
import org.infai.ses.senergy.operators.OperatorInterface;
import org.infai.ses.senergy.testing.utils.JSONHelper;
import org.infai.ses.senergy.utils.ConfigProvider;
import org.json.simple.JSONArray;
import org.junit.Assert;
import org.junit.Test;
import org.infai.ses.senergy.operators.acwindowmonitor.AcWindowMonitor;

public class CorrectionTest {

    private static Message prepared(OperatorInterface operator, String topicName, String json) {
        Message message = new Message();
        operator.configMessage(message);
        MessageModel model = new MessageModel();
        DeviceMessageModel deviceMessageModel = JSONHelper.getObjectFromJSONString(json, DeviceMessageModel.class);
        assert deviceMessageModel != null;
        model.putMessage(topicName, Helper.deviceToInputMessageModel(deviceMessageModel, topicName));
        return message.setMessage(model);
    }

    /**
     * A correction sends nothing and leaves the state alone: the run after it gives what an operator that never
     * saw the correction gives.
     */
    @Test
    public void correctionIsIgnoredAndLeavesStateUntouched() throws Exception {
        Config config = new Config(new JSONHelper().parseFile("config.json").toString());
        JSONArray messages = new JSONHelper().parseFile("messages.json");
        String topicName = config.getInputTopicsConfigs().get(0).getName();
        ConfigProvider.setConfig(config);
        OperatorInterface plain = new AcWindowMonitor();
        OperatorInterface corrected = new AcWindowMonitor();
        for (int i = 0; i < messages.size(); i++) {
            if (i == 2) {
                Message correction = prepared(corrected, topicName, "{\"device_id\":\"1\",\"value\":{\"reading\":{\"window\":22,\"acmode\":\"COOL\",\"acpowerstate\":true}},\"correction\":{\"previous\":{\"reading\":{\"window\":23}},\"source\":\"meter-extractor/jobs/1\"}}");
                Assert.assertTrue(correction.isCorrection());
                corrected.correct(correction);
                Assert.assertNull(correction.getMessage().getOutputMessage().getCorrection());
                Assert.assertTrue(correction.getMessage().getOutputMessage().getAnalytics().isEmpty());
            }
            Message a = prepared(plain, topicName, messages.get(i).toString());
            Message b = prepared(corrected, topicName, messages.get(i).toString());
            plain.run(a);
            corrected.run(b);
            Assert.assertEquals("message " + i, a.getMessage().getOutputMessage().getAnalytics(), b.getMessage().getOutputMessage().getAnalytics());
        }
    }
}
